package com.mohong.newsmap.service;

import com.mohong.newsmap.entity.NewsEvent;
import com.mohong.newsmap.repository.NewsEventRepository;
import com.mohong.newsmap.util.EntityAnchorExtractor;
import com.mohong.newsmap.util.SubjectCountryResolver;
import com.mohong.newsmap.util.TagCompatibility;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 跨事件对齐 P1：只读扫描，产出对齐建议，<b>不写任何数据</b>。
 *
 * <p>这一阶段的目的不是合并，而是用真实数据回答两个问题：
 * ① 阈值（纯向量余弦）在这批数据上误并率多少；
 * ② 按「主体国」而非 country_id 划分候选集，是否真的能挑出跨国视角。
 * 因此扫描结果只进内存 + 管理页审查，聚合表（global_event）到 P2 才建。
 *
 * <p>判定口径见 docs/design-cross-event-two-layer.md 第 3.1/3.3 节。
 */
@Service
public class CrossEventAlignmentService {

    private static final Logger log = LoggerFactory.getLogger(CrossEventAlignmentService.class);

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    /**
     * 高置信阈值（纯向量）：0.82 → 0.78，依据 P1 实测标定——近 14 天 769 个活跃事件、
     * 22 万对跨主体国候选里，向量通过 0.75 的仅 10 对，且<b>最高分 0.814</b>，
     * 即 0.82 在真实分布之外、一对都过不去；人工核这 10 对至少 8 对确为同事件。
     *
     * <p>0.82 以上几乎只剩「标题逐字重复」（通讯社稿被多国转载），而那类早已被
     * {@code existsByTitle} 全局去重拦掉——原阈值的通道与上游去重职责重叠，天然无产出。
     * 真正的增量在 0.75~0.81 的「同事件不同措辞」改写稿上，跨国改写掉分尤其多。
     *
     * <p><b>注意</b>：{@link EventClusterService#fuse} 里有另一个同名的 STRONG_COSINE（0.82），
     * 语义是「入库聚类时向量强到可以压过词面分」，降低它会让仅靠向量的匹配进入聚类、
     * 可能把同国不同事件并掉，因此<b>保持 0.82 不动</b>。两者不是同一个东西。
     */
    private static final double STRONG_COSINE = 0.78;

    /**
     * 锚点加分：共享实体锚点从「硬门」降级为「加分项」——只用于排序打破近似同分，
     * 不参与 verdict 判定，也不改变展示给审查页的原始余弦分数。
     * 实测锚点硬门在跨国对上只命中 4/10（且都是 vatican/iran/europe 这类宽泛实体），
     * 不同国家媒体对同一事件的措辞差异远大于同国媒体，硬门等于二次否决。
     */
    private static final double ANCHOR_BONUS = 0.02;
    /** 模糊带下界：低于此值连进模糊带都不配，直接丢弃 */
    private static final double MIN_COSINE = 0.50;
    /** 单次扫描事件上限：超出说明数据异常，截断而不是拖死管理页 */
    private static final int MAX_SCAN_EVENTS = 5000;
    /** 建议条数上限：审查页看不了太多，每个事件只留最佳匹配 */
    private static final int MAX_SUGGESTIONS = 200;
    /** 缓存有效期：扫描是纯计算，10 分钟内重复打开页面不必重算 */
    private static final long CACHE_TTL_MS = 10 * 60_000L;

    private final NewsEventRepository eventRepository;
    private final TransactionTemplate txTemplate;

    private volatile Report cache;
    private volatile long cacheAt = 0L;

    public CrossEventAlignmentService(NewsEventRepository eventRepository,
                                      PlatformTransactionManager txManager) {
        this.eventRepository = eventRepository;
        this.txTemplate = new TransactionTemplate(txManager);
    }

    /** 扫描结果 */
    public record Report(LocalDateTime scannedAt, int days, double threshold,
                         int scannedEvents, int skippedNoVector,
                         int crossCountryPairs, int passedVector,
                         int highCount, int fuzzyCount,
                         boolean truncated, List<Suggestion> suggestions) {}

    /**
     * 一条对齐建议：两个视角事件 + 判定依据。
     * 字段名直接作为 JSON key 给审查页用，保持扁平便于前端渲染。
     */
    public record Suggestion(long viewAId, String viewATitle, String viewACountry,
                             String viewASubject, String viewASubjectBasis,
                             long viewBId, String viewBTitle, String viewBCountry,
                             String viewBSubject, String viewBSubjectBasis,
                             double score, List<String> sharedAnchors, String verdict) {}

    /** 扫描（带缓存）。refresh=true 强制重算 */
    public Report scan(int days, double threshold, boolean refresh) {
        int d = Math.max(1, Math.min(60, days));
        double t = Math.max(MIN_COSINE, Math.min(0.99, threshold));

        Report cached = cache;
        if (!refresh && cached != null
                && cached.days() == d && Math.abs(cached.threshold() - t) < 1e-9
                && System.currentTimeMillis() - cacheAt < CACHE_TTL_MS) {
            return cached;
        }

        long started = System.currentTimeMillis();
        Report report = compute(d, t);
        cache = report;
        cacheAt = System.currentTimeMillis();
        log.info("ALIGN: 扫描完成 {} 个事件，跨主体国候选 {} 对，向量通过 {} 对，"
                        + "高置信 {} / 模糊 {}，耗时 {}ms",
                report.scannedEvents(), report.crossCountryPairs(), report.passedVector(),
                report.highCount(), report.fuzzyCount(), System.currentTimeMillis() - started);
        return report;
    }

    // ==================== 内部实现 ====================

    /** 事务内只做数据读取（毫秒级）；抽取与余弦计算全部在事务外，避免长时间占用连接 */
    private record RawEvent(long id, String title, String tag, String countryCode, byte[] embedding) {}

    /** 参与判定的轻量视图：事务外算好，避免反复访问实体代理 */
    record Snapshot(long id, String title, String tag, String countryCode,
                    String subjectCode, String basis, Set<String> anchors, float[] vec) {}

    private record Loaded(List<RawEvent> events, int skippedNoVector, boolean truncated) {}

    private Report compute(int days, double threshold) {
        LocalDateTime since = LocalDateTime.now(ZONE).minusDays(days);

        Loaded loaded = txTemplate.execute(status -> {
            List<NewsEvent> rows = eventRepository.findActiveSinceWithCountry(since);
            boolean truncated = rows.size() > MAX_SCAN_EVENTS;
            List<RawEvent> raws = new ArrayList<>();
            int skipped = 0;
            for (NewsEvent e : rows) {
                if (raws.size() >= MAX_SCAN_EVENTS) break;
                if (e.getEmbedding() == null || e.getEmbedding().length == 0) {
                    skipped++;
                    continue;
                }
                String title = e.getLatestTitle() != null && !e.getLatestTitle().isBlank()
                        ? e.getLatestTitle() : e.getTitle();
                String code = e.getCountry() == null ? null : e.getCountry().getCode();
                raws.add(new RawEvent(e.getId(), title, e.getTag(), code, e.getEmbedding()));
            }
            return new Loaded(raws, skipped, truncated);
        });
        if (loaded == null) {
            return new Report(LocalDateTime.now(ZONE), days, threshold, 0, 0, 0, 0, 0, 0, false, List.of());
        }

        // 事务外：向量解码 + 主体国推导 + 锚点抽取（纯 CPU）
        List<Snapshot> events = new ArrayList<>(loaded.events().size());
        for (RawEvent r : loaded.events()) {
            float[] vec = EmbeddingService.fromBytes(r.embedding());
            if (vec == null || vec.length == 0) {
                continue;
            }
            SubjectCountryResolver.Result subject = SubjectCountryResolver.resolve(r.title(), r.countryCode());
            events.add(new Snapshot(r.id(), r.title(), r.tag(), r.countryCode(),
                    subject.code(), subject.basis(), EntityAnchorExtractor.extract(r.title()), vec));
        }

        Map<Long, Suggestion> bestByEvent = new LinkedHashMap<>();
        int crossPairs = 0;
        int passed = 0;

        for (int i = 0; i < events.size(); i++) {
            Snapshot a = events.get(i);
            for (int j = i + 1; j < events.size(); j++) {
                Snapshot b = events.get(j);

                if (!shouldCompare(a, b)) continue;

                crossPairs++;

                float cos = EmbeddingService.cosine(a.vec(), b.vec());
                if (Float.isNaN(cos) || cos < threshold) continue;
                passed++;

                Set<String> shared = EntityAnchorExtractor.shared(a.anchors(), b.anchors());
                boolean high = cos >= STRONG_COSINE;
                Suggestion s = new Suggestion(
                        a.id(), a.title(), a.countryCode(), a.subjectCode(),
                        SubjectCountryResolver.describe(a.basis()),
                        b.id(), b.title(), b.countryCode(), b.subjectCode(),
                        SubjectCountryResolver.describe(b.basis()),
                        Math.round(cos * 1000d) / 1000d,
                        new ArrayList<>(shared),
                        high ? "HIGH" : "FUZZY");

                keepBest(bestByEvent, a.id(), s);
                keepBest(bestByEvent, b.id(), s);
            }
        }

        // 同一个 pair 可能同时是 A 和 B 的最佳匹配，按 pairKey 去重
        Map<String, Suggestion> unique = new LinkedHashMap<>();
        for (Suggestion s : bestByEvent.values()) {
            long lo = Math.min(s.viewAId(), s.viewBId());
            long hi = Math.max(s.viewAId(), s.viewBId());
            unique.putIfAbsent(lo + "-" + hi, s);
        }

        List<Suggestion> ordered = new ArrayList<>(unique.values());
        ordered.sort(Comparator
                .comparing((Suggestion s) -> "HIGH".equals(s.verdict()) ? 0 : 1)
                .thenComparing(Comparator.comparingDouble(CrossEventAlignmentService::rank).reversed()));
        if (ordered.size() > MAX_SUGGESTIONS) {
            ordered = new ArrayList<>(ordered.subList(0, MAX_SUGGESTIONS));
        }

        int high = (int) ordered.stream().filter(s -> "HIGH".equals(s.verdict())).count();
        int fuzzy = ordered.size() - high;

        return new Report(LocalDateTime.now(ZONE), days, threshold,
                loaded.events().size(), loaded.skippedNoVector(),
                crossPairs, passed, high, fuzzy, loaded.truncated(), ordered);
    }

    /** 每个事件只保留排名最高的一条建议，避免同一事件刷屏 */
    private static void keepBest(Map<Long, Suggestion> best, long eventId, Suggestion candidate) {
        Suggestion existing = best.get(eventId);
        if (existing == null || rank(candidate) > rank(existing)) {
            best.put(eventId, candidate);
        }
    }

    /**
     * 这一对要不要比对。
     *
     * <p>规则：推导不出主体国的不比（无从判断）、标签必须兼容、
     * <b>同主体国且同一记录国家才跳过</b>——那种是同一棵树内部的重复，归并仍走 attachToEvent。
     *
     * <p>为什么要把「同一记录国家」也加进跳过条件：全球聚合流的记录国家是 GLOBAL，
     * 但主体国可能是 USA（如「美联储降息」）。它与美国自己的同题事件主体国相同、记录国家不同，
     * 恰恰是两层结构要挑出来的跨树视角；早先只按主体国判断，会把这类配对整体漏掉。
     */
    static boolean shouldCompare(Snapshot a, Snapshot b) {
        if (a.subjectCode() == null || b.subjectCode() == null) return false;
        if (!TagCompatibility.compatible(a.tag(), b.tag())) return false;
        boolean sameSubject = Objects.equals(a.subjectCode(), b.subjectCode());
        boolean sameTree = Objects.equals(a.countryCode(), b.countryCode());
        return !(sameSubject && sameTree);
    }

    /**
     * 排序证据分：余弦为主，共享锚点给 {@link #ANCHOR_BONUS} 的小幅加分。
     * 只影响「同分附近谁排前面」，不改变 {@code Suggestion.score()} 展示值——
     * 审查页看到的始终是原始余弦，不会被加分污染。
     */
    static double rank(Suggestion s) {
        return s.score() + (s.sharedAnchors().isEmpty() ? 0 : ANCHOR_BONUS);
    }

    /** 仅供单测：直接跑判定，绕过仓库与事务 */
    static Suggestion judgeForTest(Snapshot a, Snapshot b, double threshold) {
        if (!shouldCompare(a, b)) return null;
        float cos = EmbeddingService.cosine(a.vec(), b.vec());
        if (Float.isNaN(cos) || cos < threshold) return null;
        Set<String> shared = EntityAnchorExtractor.shared(a.anchors(), b.anchors());
        boolean high = cos >= STRONG_COSINE;
        return new Suggestion(
                a.id(), a.title(), a.countryCode(), a.subjectCode(), SubjectCountryResolver.describe(a.basis()),
                b.id(), b.title(), b.countryCode(), b.subjectCode(), SubjectCountryResolver.describe(b.basis()),
                Math.round(cos * 1000d) / 1000d, new ArrayList<>(new LinkedHashSet<>(shared)),
                high ? "HIGH" : "FUZZY");
    }
}
