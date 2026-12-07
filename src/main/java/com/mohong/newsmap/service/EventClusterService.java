package com.mohong.newsmap.service;

import com.mohong.newsmap.entity.Country;
import com.mohong.newsmap.entity.NewsEvent;
import com.mohong.newsmap.entity.NewsItem;
import com.mohong.newsmap.repository.NewsEventRepository;
import com.mohong.newsmap.repository.NewsItemRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 事件聚类（第 2 档：词面规则 + 向量语义双通道）。
 *
 * 词面通道：同一国家 + 14 天时间窗内的新闻，用**加权词元重合度**判断是否属于同一事件的后续报道。
 * 命中则挂到已有事件下（事件链延长），否则新建事件。
 *
 * 为什么用加权 overlap 系数而不是 Jaccard：
 *  - 标题只有 8~12 个词，Jaccard 的分母会随两侧词元数一起膨胀，
 *    「标题 vs 累积了 40 个词元的事件」天然打不满分，实测导致 92% 的事件只有一条报道；
 *  - overlap 系数（交集权重 / 较小一侧总权重）只看「短的那一侧有多少被覆盖」，
 *    对长度悬殊的两侧公平，正是「这条新闻是否属于该事件」要问的问题。
 *
 * 权重设计：标题词 2.0、摘要中的专名/数字 1.5、引号内专名 2.5、中文二元组 1.0。
 * 摘要只取**专有名词与数字**这类高区分度词元，不取普通词汇——
 * 否则摘要里的套话会把所有同题材新闻拉到一起。
 *
 * 向量通道（EmbeddingService 可用时）：新闻与事件中心向量的余弦相似度。
 *  - 词面抓不到「换措辞」（停火 vs 休战协议），向量正好互补；
 *  - 融合规则见 fuse()：强向量直接过、中等向量需词面沾边，词面通道行为完全不变；
 *  - 事件中心 = 成员向量的运行均值，随报道演进。
 *
 * 精度控制（实测误并的主要来源都在这里）：
 *  - 国家名与派生词（Russian/Japanese/australia's…）全部剔除，
 *    否则「澳大利亚的天气」会因为共享 australian 并进「澳大利亚的世界杯」；
 *  - 通用新闻词（live/update/breaking/strategy/unveil…）进停用表，避免靠套话桥接；
 *  - 词面通道至少共享 2 个词元才判定相关，单个偶然命中（尤其中文二元组）不算。
 *
 * 本类只保留编排（入口/重建/清理/质检）。词元提取与加权、相似度与阈值、候选筛选、
 * 事件合并落库、向量回填分别在 EventTerms / EventSimilarity / EventCandidateFinder /
 * EventMerger / EventEmbeddingBackfill（同包，包私有纯逻辑类）。
 */
@Service
public class EventClusterService {

    private static final Logger log = LoggerFactory.getLogger(EventClusterService.class);

    /** 相似度阈值：低于此值视为新事件。用 scripts/dev/cluster_tune.py 在真实库上标定 */
    static final double SIMILARITY_THRESHOLD = EventSimilarity.SIMILARITY_THRESHOLD;
    /** 同标签加权：标签一致说明主题相近，给予小额加分 */
    static final double SAME_TAG_BONUS = EventSimilarity.SAME_TAG_BONUS;
    /** 事件活跃窗口（天）：超过则不再参与归并 */
    static final int EVENT_WINDOW_DAYS = 14;
    /** 每次匹配的最多候选事件数 */
    static final int CANDIDATE_LIMIT = EventCandidateFinder.CANDIDATE_LIMIT;
    /** 事件关键词上限，防止无限膨胀导致相似度稀释 */
    static final int MAX_KEYWORDS = EventMerger.MAX_KEYWORDS;

    // ============ 向量融合阈值（实现在 EventSimilarity） ============

    /** 强向量：余弦达到此值几乎必然同事件，词面为 0（完全改写）也直接并入 */
    static final double STRONG_COSINE = EventSimilarity.STRONG_COSINE;
    /** 中等向量下限：配合词面沾边（≥LEXICAL_FOR_COSINE）时并入 */
    static final double COSINE_MIN = EventSimilarity.COSINE_MIN;
    /** 中等向量要求的最低词面分：防止「同题材不同事件」纯靠语义被并掉 */
    static final double LEXICAL_FOR_COSINE = EventSimilarity.LEXICAL_FOR_COSINE;

    // ============ 词元权重（实现在 EventTerms） ============

    /** 标题词：编辑提炼过的信息，最能代表事件 */
    static final double W_TITLE = EventTerms.W_TITLE;
    /** 摘要中的专名/数字：补充「换措辞」时的召回 */
    static final double W_SUMMARY = EventTerms.W_SUMMARY;
    /** 引号内专名与引语：同一事件的不同报道常引用同一人名 */
    static final double W_QUOTED = EventTerms.W_QUOTED;
    /** 数字（年份/量级/伤亡数）：区分度很高 */
    static final double W_NUMBER = EventTerms.W_NUMBER;
    /** 中文二元组：无分词器时的近似，噪声偏大所以权重最低 */
    static final double W_CJK = EventTerms.W_CJK;

    private final NewsEventRepository eventRepository;
    private final NewsItemRepository newsItemRepository;
    /** 候选筛选：同国家 + 活跃窗口内按词面/向量打分取最优 */
    private final EventCandidateFinder candidateFinder;
    /** 事件创建与合并落库 */
    private final EventMerger merger;
    /** 重建前的向量回填（分批短事务） */
    private final EventEmbeddingBackfill embeddingBackfill;
    /** 重建专用：分阶段短事务执行（见 rebuildAll 注释） */
    private final TransactionTemplate txTemplate;

    public EventClusterService(NewsEventRepository eventRepository,
                               NewsItemRepository newsItemRepository,
                               EmbeddingService embeddingService,
                               PlatformTransactionManager txManager) {
        this.eventRepository = eventRepository;
        this.newsItemRepository = newsItemRepository;
        this.txTemplate = new TransactionTemplate(txManager);
        this.candidateFinder = new EventCandidateFinder(eventRepository);
        this.merger = new EventMerger(eventRepository, newsItemRepository);
        this.embeddingBackfill = new EventEmbeddingBackfill(embeddingService, newsItemRepository, txTemplate);
    }

    // ============ 对外入口 ============

    /**
     * 把一条新闻归入事件：命中已有事件则延长事件链，否则新建事件。
     * 在新闻落库后调用（NewsService.createNews），与新闻保存同一事务。
     *
     * @return 归属的事件；标题无有效关键词时返回 null（该新闻不参与事件树）
     */
    // 注意：这里刻意不加 @Transactional——调用方（createNews/rebuildAll）均已有事务，
    // 若本方法自带事务，抛出的异常会穿过代理把共享事务标记 rollback-only，
    // 导致调用方的 catch("聚类失败不应阻断入库") 失效，新闻与聚类一起回滚。
    public NewsEvent attachToEvent(NewsItem item) {
        if (item == null || item.getTitle() == null || item.getPublishedAt() == null) {
            return null;
        }
        Map<String, Double> tokens = EventTerms.extractTokens(item.getTitle(), item.getSummary(), item.getCountry());
        float[] itemVec = EmbeddingService.fromBytes(item.getEmbedding());
        if (tokens.isEmpty() && itemVec == null) {
            log.debug("EVENT: 标题无有效关键词且无向量，跳过聚类 - {}", item.getTitle());
            return null;
        }

        LocalDateTime since = item.getPublishedAt().minusDays(EVENT_WINDOW_DAYS);
        EventCandidateFinder.Match best = candidateFinder.findBest(item, tokens, itemVec, since);

        if (best != null && best.score() >= SIMILARITY_THRESHOLD) {
            merger.extendEvent(best.event(), item, tokens);
            log.debug("EVENT: 归入已有事件 #{} (score={}) - {}", best.event().getId(),
                    String.format("%.2f", best.score()), item.getTitle());
            return best.event();
        }

        NewsEvent created = merger.createEvent(item, tokens);
        log.debug("EVENT: 新建事件 #{} - {}", created.getId(), item.getTitle());
        return created;
    }

    /**
     * 全量重建：清空现有事件与关联，按时间从早到晚重新聚类。
     * 用于存量数据回填或调整参数后重新计算。
     *
     * 【为什么分阶段短事务而不是一个大事务】（01:17 实测教训）：
     * 重建曾作为单个事务运行——`clearEventLinks`（UPDATE 全表）的行锁要持有到
     * 3540 条逐个挂完 + 向量回填结束，几十秒；启动回填与第一轮采集同时开跑时，
     * 采集的 insert 等锁 50 秒超时（InnoDB innodb_lock_wait_timeout），整轮采集报废。
     * 拆成「清空 → 向量回填（分批）→ 逐条挂事件（每条一个事务）→ 关闭过期」四段，
     * 锁只按秒持有，采集可以随时插进来，两边互不阻塞。
     */
    /** 重建互斥锁：防止启动回填线程与管理员手动重建并发跑，互相清空对方写入 */
    private final AtomicBoolean rebuilding = new AtomicBoolean(false);

    public Map<String, Object> rebuildAll() {
        if (!rebuilding.compareAndSet(false, true)) {
            log.warn("EVENT: 已有重建任务在执行，忽略本次请求");
            Map<String, Object> busy = new LinkedHashMap<>();
            busy.put("busy", true);
            return busy;
        }
        try {
            long total = newsItemRepository.count();

            // 阶段 1：清空关联与旧事件（秒级短事务，快速释放 news_item 行锁）
            txTemplate.executeWithoutResult(status -> {
                newsItemRepository.clearEventLinks();
                eventRepository.deleteAllInBatch();
            });

            List<NewsItem> items = newsItemRepository.findAllActiveOldestFirst();

            // 阶段 2：向量回填（分批短事务）
            int embedded = embeddingBackfill.backfill(items);

            // 阶段 3：逐条挂事件（每条独立短事务，单条失败只跳过该条）
            int linked = 0;
            int failed = 0;
            for (NewsItem item : items) {
                try {
                    NewsEvent event = txTemplate.execute(status -> attachToEvent(item));
                    if (event != null) linked++;
                } catch (Exception e) {
                    failed++;
                    if (failed <= 3) log.warn("EVENT: 重建单条挂接失败 id={} - {}", item.getId(), e.getMessage());
                }
            }

            // 阶段 4：关闭过期事件
            int closed = txTemplate.execute(status -> closeStaleEvents());

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("busy", false);
            result.put("totalNews", total);
            result.put("processedNews", items.size());
            result.put("embeddedNews", embedded);
            result.put("linkedNews", linked);
            result.put("failedNews", failed);
            result.put("events", eventRepository.count());
            result.put("activeEvents", eventRepository.countActive());
            result.put("closedEvents", closed);
            log.info("EVENT: 全量重建完成 - 处理 {} 条新闻（失败 {}），生成 {} 个事件（活跃 {}）",
                    items.size(), failed, eventRepository.count(), eventRepository.countActive());
            return result;
        } finally {
            rebuilding.set(false);
        }
    }

    /** 关闭 14 天无新报道的事件；每天凌晨 3:30 执行。
     *  @Modifying 更新必须有写事务——单独靠仓库类级 readOnly 事务会直接报错 */
    @Transactional
    @Scheduled(cron = "0 30 3 * * *")
    public int closeStaleEvents() {
        int closed = eventRepository.closeStale(LocalDateTime.now().minusDays(EVENT_WINDOW_DAYS));
        if (closed > 0) {
            log.info("EVENT: 关闭 {} 个超过 {} 天无新报道的事件", closed, EVENT_WINDOW_DAYS);
        }
        return closed;
    }

    /**
     * 聚类质检抽样：随机抽 N 个活跃事件（≥2 条报道），返回事件内全部成员标题
     * 及各自与事件关键词的归并得分。供人工评估 SIMILARITY_THRESHOLD 的合理性——
     * 成员得分普遍远超阈值说明事件凝聚良好；大量成员压着阈值说明词元稀释或误归。
     */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> auditSample(int limit) {
        int safeLimit = Math.min(Math.max(limit, 1), 20);
        List<NewsEvent> events = eventRepository.findRandomActive(2, safeLimit);
        List<Map<String, Object>> result = new ArrayList<>();
        for (NewsEvent e : events) {
            Map<String, Double> eventTokens = EventTerms.parseEventTokens(e.getKeywords());
            List<Map<String, Object>> members = new ArrayList<>();
            for (NewsItem n : newsItemRepository.findActiveByEventId(e.getId())) {
                Map<String, Double> tokens = EventTerms.extractTokens(n.getTitle(), n.getSummary(), n.getCountry());
                double sim = EventSimilarity.similarity(tokens, eventTokens);
                if (n.getTag() != null && n.getTag().equalsIgnoreCase(e.getTag())) {
                    sim += EventSimilarity.SAME_TAG_BONUS;
                }
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("title", n.getTitle());
                m.put("publishedAt", n.getPublishedAt() == null ? null : n.getPublishedAt().toString());
                m.put("severity", n.getSeverity());
                m.put("score", Math.round(sim * 100) / 100.0);
                members.add(m);
            }
            members.sort((a, b) -> Double.compare((Double) b.get("score"), (Double) a.get("score")));
            Map<String, Object> ev = new LinkedHashMap<>();
            ev.put("eventId", e.getId());
            ev.put("title", e.getTitle());
            ev.put("latestTitle", e.getLatestTitle());
            ev.put("tag", e.getTag());
            ev.put("newsCount", e.getNewsCount());
            ev.put("keywordCount", eventTokens.size());
            ev.put("members", members);
            result.add(ev);
        }
        return result;
    }

    // ============ 包私有静态委托 ============

    // 以下算法实现已拆到同包类，这里保留同名同签名的委托：
    // EventSectionizer 与既有单测（EventClusterServiceTest / EventClusterServiceFuseTest）直接调用它们。

    static Map<String, Double> extractTokens(String title, String summary, Country country) {
        return EventTerms.extractTokens(title, summary, country);
    }

    static String normalize(String word) {
        return EventTerms.normalize(word);
    }

    static Map<String, Double> parseEventTokens(String keywords) {
        return EventTerms.parseEventTokens(keywords);
    }

    static double weightOf(String token) {
        return EventTerms.weightOf(token);
    }

    static double similarity(Map<String, Double> item, Map<String, Double> event) {
        return EventSimilarity.similarity(item, event);
    }

    static double fuse(double lexical, float cosine) {
        return EventSimilarity.fuse(lexical, cosine);
    }

    static boolean tagsCompatible(String a, String b) {
        return EventSimilarity.tagsCompatible(a, b);
    }

    static byte[] updateEventEmbedding(NewsEvent event, NewsItem item, int newCount) {
        return EventMerger.updateEmbedding(event, item, newCount);
    }
}
