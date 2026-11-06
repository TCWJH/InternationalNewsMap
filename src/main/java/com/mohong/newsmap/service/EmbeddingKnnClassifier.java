package com.mohong.newsmap.service;

import com.mohong.newsmap.repository.NewsItemRepository;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 基于 embedding 的 kNN 分类兜底：关键词表判为 GENERAL 的新闻，用向量在
 * 「存量已分类新闻」里找最近的 K 个邻居投票。
 *
 * 为什么做成 kNN 而不是训练分类器：
 *  - 零标注成本——库里每条非 GENERAL 新闻就是训练样本，随入库自动生长；
 *  - 零训练流程——新增类别/关键词调权后无需重训，重启即生效；
 *  - 精度可解释——top 邻居就是「最像这条新闻的已分类新闻」，可人工复核。
 *
 * 置信控制（宁缺毋滥，只挪最有把握的）：
 *  - K=5 票 ≥3 且最高票中最相似邻居 ≥ CONFIDENT_COSINE 才改判，否则保持 GENERAL。
 *
 * 模型停用时（向量全空）自动退化为空操作，一切照旧走关键词表。
 */
@Service
public class EmbeddingKnnClassifier {

    private static final Logger log = LoggerFactory.getLogger(EmbeddingKnnClassifier.class);

    /** 邻居数 */
    static final int K = 5;
    /** 最低票数（K 中至少这么多同标签） */
    static final int MIN_VOTES = 3;
    /** 最高票邻居里最相似者的余弦下限：低于此说明只是「同题材」，不是「同类」 */
    static final double CONFIDENT_COSINE = 0.55;
    /** 参与投票的邻居余弦下限 */
    static final double NEIGHBOR_COSINE = 0.45;

    /**
     * 样本缓存：tag → 向量列表。启动时从库加载，此后随入库增量注册。
     * 并发容器：采集调度线程 classify 的同时，管理员 HTTP 线程可能 addSample。
     */
    private final Map<String, List<float[]>> samples = new ConcurrentHashMap<>();
    private volatile boolean loaded = false;
    /** 缓存为空时的上次重载尝试：限制重载频率（10 分钟一次），避免每次分类都打库 */
    private volatile long lastReloadAttempt = 0L;

    private final NewsItemRepository newsItemRepository;
    private final EmbeddingService embeddingService;

    public EmbeddingKnnClassifier(NewsItemRepository newsItemRepository,
                                  EmbeddingService embeddingService) {
        this.newsItemRepository = newsItemRepository;
        this.embeddingService = embeddingService;
    }

    @PostConstruct
    public void loadSamples() {
        try {
            List<Object[]> rows = newsItemRepository.findTagEmbeddingPairs();
            int count = 0;
            for (Object[] row : rows) {
                float[] vec = EmbeddingService.fromBytes((byte[]) row[1]);
                if (vec == null) continue;
                samples.computeIfAbsent((String) row[0], k -> new CopyOnWriteArrayList<>()).add(vec);
                count++;
            }
            loaded = true;
            log.info("PRTS TAG-KNN: kNN 分类种子加载完成，共 {} 个样本、{} 个类别", count, samples.size());
        } catch (Exception e) {
            // 启动期数据库尚不可用等场景：不阻塞启动， General 兜底逻辑照常
            log.warn("PRTS TAG-KNN: 分类种子加载失败，kNN 兜底暂不可用 - {}", e.getMessage());
        }
    }

    /**
     * 对关键词表判为 GENERAL 的新闻做 kNN 兜底分类。
     *
     * @param text    编码文本（标题+摘要）
     * @param vec     调用方已算好的向量（可为 null，此时现场计算；服务停用则放弃）
     * @return 有信心时返回标签，否则 empty（调用方保持 GENERAL）
     */
    public Optional<String> classify(String text, float[] vec) {
        if (!loaded) return Optional.empty();
        // 启动时向量可能尚未回填（种子 0 个）——缓存为空时定期重载一次，
        // 让回填完成的存量样本尽快生效
        if (samples.isEmpty() && System.currentTimeMillis() - lastReloadAttempt > 10 * 60_000L) {
            lastReloadAttempt = System.currentTimeMillis();
            loadSamples();
        }
        float[] v = vec != null ? vec : embeddingService.embed(text);
        if (v == null) return Optional.empty();
        return classify(v);
    }

    /** 纯向量入口（包私有，便于单测）：在缓存样本上做 top-K 投票 */
    Optional<String> classify(float[] vec) {
        // 线性扫描：样本量万级以内单条 <5ms，完全够用
        List<float[]> all = new ArrayList<>();
        samples.values().forEach(all::addAll);
        if (all.size() < MIN_VOTES) return Optional.empty();

        record Scored(String tag, double cos) {}
        List<Scored> scored = new ArrayList<>();
        for (Map.Entry<String, List<float[]>> e : samples.entrySet()) {
            for (float[] s : e.getValue()) {
                double cos = EmbeddingService.cosine(vec, s);
                if (!Double.isNaN(cos) && cos >= NEIGHBOR_COSINE) {
                    scored.add(new Scored(e.getKey(), cos));
                }
            }
        }
        if (scored.size() < MIN_VOTES) return Optional.empty();
        scored.sort(Comparator.comparingDouble(Scored::cos).reversed());
        List<Scored> topK = scored.subList(0, Math.min(K, scored.size()));

        Map<String, Integer> votes = new HashMap<>();
        for (Scored s : topK) votes.merge(s.tag(), 1, Integer::sum);

        Map.Entry<String, Integer> best = votes.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .orElse(null);
        if (best == null || best.getValue() < MIN_VOTES) return Optional.empty();
        // 最高票邻居里最相似者必须足够近，防止「同题材不同类」靠票数硬凑
        double bestCos = topK.stream()
                .filter(s -> s.tag().equals(best.getKey()))
                .mapToDouble(Scored::cos)
                .max()
                .orElse(0);
        if (bestCos < CONFIDENT_COSINE) return Optional.empty();

        log.debug("PRTS TAG-KNN: {} 票 (bestCos={}) → {}", best.getValue(),
                String.format("%.3f", bestCos), best.getKey());
        return Optional.of(best.getKey());
    }

    /** 新的非 GENERAL 新闻入库后注册为样本，让分类器随数据生长 */
    public void addSample(String tag, float[] vec) {
        if (tag == null || "GENERAL".equalsIgnoreCase(tag) || vec == null) return;
        samples.computeIfAbsent(tag.toUpperCase(), k -> new CopyOnWriteArrayList<>()).add(vec);
    }
}
