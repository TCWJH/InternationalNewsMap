package com.mohong.newsmap.service;

import com.mohong.newsmap.entity.Country;
import com.mohong.newsmap.entity.NewsEvent;
import com.mohong.newsmap.entity.NewsItem;
import com.mohong.newsmap.repository.NewsEventRepository;
import com.mohong.newsmap.repository.NewsItemRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
 */
@Service
public class EventClusterService {

    private static final Logger log = LoggerFactory.getLogger(EventClusterService.class);

    /** 相似度阈值：低于此值视为新事件。用 scripts/dev/cluster_tune.py 在真实库上标定 */
    static final double SIMILARITY_THRESHOLD = 0.30;
    /** 同标签加权：标签一致说明主题相近，给予小额加分 */
    static final double SAME_TAG_BONUS = 0.04;
    /** 事件活跃窗口（天）：超过则不再参与归并 */
    static final int EVENT_WINDOW_DAYS = 14;
    /** 每次匹配的最多候选事件数 */
    static final int CANDIDATE_LIMIT = 120;
    /** 事件关键词上限，防止无限膨胀导致相似度稀释 */
    static final int MAX_KEYWORDS = 40;

    // ============ 向量融合阈值 ============

    /** 强向量：余弦达到此值几乎必然同事件，词面为 0（完全改写）也直接并入 */
    static final double STRONG_COSINE = 0.82;
    /** 中等向量下限：配合词面沾边（≥LEXICAL_FOR_COSINE）时并入 */
    static final double COSINE_MIN = 0.72;
    /** 中等向量要求的最低词面分：防止「同题材不同事件」纯靠语义被并掉 */
    static final double LEXICAL_FOR_COSINE = 0.08;

    /** 向量回填批大小 */
    private static final int EMBED_BATCH = 64;

    // ============ 词元权重 ============

    /** 标题词：编辑提炼过的信息，最能代表事件 */
    static final double W_TITLE = 2.0;
    /** 摘要中的专名/数字：补充「换措辞」时的召回 */
    static final double W_SUMMARY = 1.5;
    /** 引号内专名与引语：同一事件的不同报道常引用同一人名 */
    static final double W_QUOTED = 2.5;
    /** 数字（年份/量级/伤亡数）：区分度很高 */
    static final double W_NUMBER = 2.0;
    /** 中文二元组：无分词器时的近似，噪声偏大所以权重最低 */
    static final double W_CJK = 1.0;

    /**
     * 英文停用词：高频且无区分度。
     * 后半段是实测误并的元凶——live/update/breaking 这类栏目词，以及
     * strategy/unveil/announce 这类「通用动作词」，会让两件不同的事因为套话连在一起。
     */
    private static final Set<String> EN_STOPWORDS = new HashSet<>(Arrays.asList((
            "the,and,for,with,from,that,this,these,those,will,would," +
            "says,said,say,told,tell,after,before,amid,over,into,onto," +
            "has,have,had,been,being,are,was,were,its,their,they," +
            "you,your,our,his,her,them,but,not,nor,yet,also,than," +
            "new,news,report,reports,reported,today,now,more,most,less," +
            "about,against,between,during,under,while,what,when,where," +
            "who,whom,how,why,ahead,set,may,might,can,could,should," +
            "one,two,three,first,last,next,day,days,week,weeks," +
            "year,years,month,time,times,top,key,major,global,world," +
            "minister,government,official,officials,country,state,plan,plans," +
            "deal,talks,warns,urges,calls,seeks,gets,make," +
            "makes,made,take,takes,took,give,gives,gave,come,comes," +
            "just,like,still,even,back,down,out,off,here,there," +
            "live,latest,breaking,update,updates,watch,video,photos,explainer," +
            "analysis,opinion,recap,preview,review,guide,tips,recap," +
            "strategy,unveil,unveils,announce,announces,announced," +
            "launch,launches,launched,reveal,reveals,revealed," +
            "poised,claim,claims,reportedly,likely,amid,said").split(",")));

    /**
     * 国家派生词：与国名本身一样从词元中剔除。
     * 若不剔除，「Australia's weather」与「Australia's World Cup」会因共享
     * australia's/australian 被判为同一事件——这是实测里最主要的误并来源。
     */
    private static final Map<String, List<String>> DEMONYMS = buildDemonyms();

    private static Map<String, List<String>> buildDemonyms() {
        Map<String, List<String>> m = new HashMap<>();
        m.put("CHINA", List.of("chinese", "beijing", "shanghai"));
        m.put("USA", List.of("american", "americans", "washington", "pentagon"));
        m.put("RUSSIA", List.of("russian", "russians", "moscow", "kremlin"));
        m.put("JAPAN", List.of("japanese", "tokyo"));
        m.put("INDIA", List.of("indian", "indians", "delhi"));
        m.put("SOUTHKOREA", List.of("korean", "koreans", "seoul"));
        m.put("GERMANY", List.of("german", "germans", "berlin"));
        m.put("FRANCE", List.of("french", "paris"));
        m.put("UK", List.of("british", "britain", "london", "england", "scottish", "welsh"));
        m.put("ITALY", List.of("italian", "italians", "rome"));
        m.put("SPAIN", List.of("spanish", "madrid"));
        m.put("BRAZIL", List.of("brazilian", "brazilians", "brasilia"));
        m.put("CANADA", List.of("canadian", "canadians", "ottawa"));
        m.put("MEXICO", List.of("mexican", "mexicans"));
        m.put("AUSTRALIA", List.of("australian", "australians", "sydney", "canberra"));
        m.put("SAUDI", List.of("saudi", "riyadh"));
        m.put("TURKEY", List.of("turkish", "ankara", "istanbul"));
        m.put("EGYPT", List.of("egyptian", "egyptians", "cairo"));
        m.put("SOUTHAFRICA", List.of("johannesburg"));
        m.put("ARGENTINA", List.of("argentine", "argentinian", "argentinians"));
        m.put("INDONESIA", List.of("indonesian", "indonesians", "jakarta"));
        return Map.copyOf(m);
    }

    /** 英文词：4 字符以上（允许中间/结尾的撇号，以便后续归一所有格） */
    private static final Pattern EN_WORD = Pattern.compile("[a-z][a-z0-9']{2,}");
    private static final Pattern NUMBER = Pattern.compile("\\d+(?:\\.\\d+)?");
    private static final Pattern CJK_SEGMENT = Pattern.compile("[\\u4e00-\\u9fa5]{2,}");
    /** 引号内容（人名/机构名/直接引语）：直引号与中文弯引号 */
    private static final Pattern QUOTED = Pattern.compile("[\"\u201C]([^\"\u201D]{2,60})[\"\u201D]");
    private static final Pattern QUOTE_EN_WORD = Pattern.compile("[a-z0-9]{3,}");
    /** 摘要中的候选专名：首字母大写 */
    private static final Pattern CAP_WORD = Pattern.compile("\\b[A-Z][a-zA-Z0-9]{2,}\\b");
    /** 单条标题最多提取的引号词元数，防止长引语稀释相似度 */
    private static final int MAX_QUOTE_TOKENS = 8;
    /** 摘要最多贡献的词元数：只取高区分度的专名/数字，不贪多 */
    private static final int MAX_SUMMARY_TOKENS = 24;

    private final NewsEventRepository eventRepository;
    private final NewsItemRepository newsItemRepository;
    private final EmbeddingService embeddingService;
    /** 重建专用：分阶段短事务执行（见 rebuildAll 注释） */
    private final TransactionTemplate txTemplate;

    public EventClusterService(NewsEventRepository eventRepository,
                               NewsItemRepository newsItemRepository,
                               EmbeddingService embeddingService,
                               PlatformTransactionManager txManager) {
        this.eventRepository = eventRepository;
        this.newsItemRepository = newsItemRepository;
        this.embeddingService = embeddingService;
        this.txTemplate = new TransactionTemplate(txManager);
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
        Map<String, Double> tokens = extractTokens(item.getTitle(), item.getSummary(), item.getCountry());
        float[] itemVec = EmbeddingService.fromBytes(item.getEmbedding());
        if (tokens.isEmpty() && itemVec == null) {
            log.debug("EVENT: 标题无有效关键词且无向量，跳过聚类 - {}", item.getTitle());
            return null;
        }

        LocalDateTime since = item.getPublishedAt().minusDays(EVENT_WINDOW_DAYS);
        List<NewsEvent> candidates = eventRepository.findCandidates(
                item.getCountry().getCode(), since, PageRequest.of(0, CANDIDATE_LIMIT));

        NewsEvent best = null;
        double bestScore = 0;

        for (NewsEvent candidate : candidates) {
            // 标签差异过大（如体育 vs 司法）几乎不可能是同一事件，直接跳过；
            // GENERAL 是兜底类，不参与排除，否则一半新闻无法归并。
            if (!tagsCompatible(item.getTag(), candidate.getTag())) continue;

            double score = similarity(tokens, parseEventTokens(candidate.getKeywords()));
            // 向量通道：与事件语义中心的余弦融合进词面分（模型停用时保持纯词面）
            float[] candVec = EmbeddingService.fromBytes(candidate.getEmbedding());
            score = fuse(score, EmbeddingService.cosine(itemVec, candVec));
            if (item.getTag() != null && item.getTag().equalsIgnoreCase(candidate.getTag())) {
                score += SAME_TAG_BONUS;
            }
            if (score > bestScore) {
                bestScore = score;
                best = candidate;
            }
        }

        if (best != null && bestScore >= SIMILARITY_THRESHOLD) {
            extendEvent(best, item, tokens);
            log.debug("EVENT: 归入已有事件 #{} (score={}) - {}", best.getId(),
                    String.format("%.2f", bestScore), item.getTitle());
            return best;
        }

        NewsEvent created = createEvent(item, tokens);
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
            int embedded = backfillEmbeddings(items);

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
            Map<String, Double> eventTokens = parseEventTokens(e.getKeywords());
            List<Map<String, Object>> members = new ArrayList<>();
            for (NewsItem n : newsItemRepository.findActiveByEventId(e.getId())) {
                Map<String, Double> tokens = extractTokens(n.getTitle(), n.getSummary(), n.getCountry());
                double sim = similarity(tokens, eventTokens);
                if (n.getTag() != null && n.getTag().equalsIgnoreCase(e.getTag())) {
                    sim += SAME_TAG_BONUS;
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

    // ============ 内部实现 ============

    /**
     * 重建前批量回填缺失向量：编码在批内进行（embedBatch 才有吞吐），
     * 落库走 @Modifying 更新。模型停用时返回 0，重建退回纯词面。
     */
    private int backfillEmbeddings(List<NewsItem> items) {
        if (!embeddingService.isAvailable()) return 0;
        List<NewsItem> missing = new ArrayList<>();
        for (NewsItem item : items) {
            if (item.getEmbedding() == null) missing.add(item);
        }
        if (missing.isEmpty()) return 0;

        long start = System.currentTimeMillis();
        int done = 0;
        for (int from = 0; from < missing.size(); from += EMBED_BATCH) {
            List<NewsItem> batch = missing.subList(from, Math.min(from + EMBED_BATCH, missing.size()));
            List<String> texts = new ArrayList<>(batch.size());
            for (NewsItem item : batch) {
                texts.add(item.getTitle() + (item.getSummary() != null ? " " + item.getSummary() : ""));
            }
            List<float[]> vectors = embeddingService.embedBatch(texts);
            if (vectors == null) break; // 推理失败：保持剩余为空，聚类走词面
            Integer batchDone = txTemplate.execute(status -> {
                int c = 0;
                for (int i = 0; i < batch.size() && i < vectors.size(); i++) {
                    NewsItem item = batch.get(i);
                    item.setEmbedding(EmbeddingService.toBytes(vectors.get(i)));
                    newsItemRepository.updateEmbedding(item.getId(), item.getEmbedding());
                    c++;
                }
                return c;
            });
            done += batchDone != null ? batchDone : 0;
        }
        log.info("EVENT: 向量回填完成 {}/{} 条，耗时 {}ms", done, missing.size(),
                System.currentTimeMillis() - start);
        return done;
    }

    private void extendEvent(NewsEvent event, NewsItem item, Map<String, Double> tokens) {
        event.setNewsCount(event.getNewsCount() + 1);
        event.setLastSeen(maxTime(event.getLastSeen(), item.getPublishedAt()));
        event.setFirstSeen(minTime(event.getFirstSeen(), item.getPublishedAt()));
        event.setLatestTitle(item.getTitle());
        if (severityRank(item.getSeverity()) > severityRank(event.getSeverity())) {
            event.setSeverity(item.getSeverity());
        }
        event.setKeywords(mergeKeywords(event.getKeywords(), tokens));
        event.setEmbedding(updateEventEmbedding(event, item, event.getNewsCount()));
        eventRepository.save(event);

        item.setEvent(event);
        newsItemRepository.save(item);
    }

    private NewsEvent createEvent(NewsItem item, Map<String, Double> tokens) {
        NewsEvent event = new NewsEvent();
        event.setCountry(item.getCountry());
        event.setTitle(item.getTitle());
        event.setLatestTitle(item.getTitle());
        event.setTag(item.getTag());
        event.setSeverity(item.getSeverity());
        event.setNewsCount(1);
        event.setFirstSeen(item.getPublishedAt());
        event.setLastSeen(item.getPublishedAt());
        event.setStatus("ACTIVE");
        event.setKeywords(mergeKeywords(null, tokens));
        event.setEmbedding(item.getEmbedding());
        NewsEvent saved = eventRepository.save(event);

        item.setEvent(saved);
        newsItemRepository.save(item);
        return saved;
    }

    /**
     * 事件语义中心的运行均值更新：new_center = normalize((center*n + v) / (n+1))。
     * 事件随报道演进语义微移，但早期成员仍有惯性，不会被单条噪声报道拽走。
     * 任一侧无向量时保持原值（或首次继承新闻向量）。
     */
    static byte[] updateEventEmbedding(NewsEvent event, NewsItem item, int newCount) {
        float[] center = EmbeddingService.fromBytes(event.getEmbedding());
        float[] vec = EmbeddingService.fromBytes(item.getEmbedding());
        if (vec == null) return event.getEmbedding();
        if (center == null || center.length != vec.length) return item.getEmbedding();
        float[] merged = new float[center.length];
        for (int i = 0; i < center.length; i++) {
            merged[i] = (center[i] * (newCount - 1) + vec[i]) / newCount;
        }
        // 重新归一化，保证余弦可比
        double norm = 0;
        for (float x : merged) norm += x * x;
        if (norm > 0) {
            float inv = (float) (1.0 / Math.sqrt(norm));
            for (int i = 0; i < merged.length; i++) merged[i] *= inv;
        }
        return EmbeddingService.toBytes(merged);
    }

    /**
     * 词面分与向量余弦的融合（包私有静态，便于单测）。
     * 返回值语义与词面分同尺度（与 SIMILARITY_THRESHOLD/SAME_TAG_BONUS 兼容）：
     *  - 向量不可用（NaN）：原样返回词面分——行为与旧版完全一致；
     *  - 强向量（≥STRONG_COSINE）：直接返回该值（必然过阈值）；
     *  - 中等向量（≥COSINE_MIN）且词面沾边（≥LEXICAL_FOR_COSINE）：返回该值；
     *  - 其余：返回词面分，向量不产生副作用。
     */
    static double fuse(double lexical, float cosine) {
        if (Float.isNaN(cosine)) return lexical;
        if (cosine >= STRONG_COSINE) return Math.max(lexical, cosine);
        if (cosine >= COSINE_MIN && lexical >= LEXICAL_FOR_COSINE) return Math.max(lexical, cosine);
        return lexical;
    }

    /** 标签是否可能属于同一事件：相同、任一为空或任一为 GENERAL 都放行 */
    static boolean tagsCompatible(String a, String b) {
        if (a == null || b == null) return true;
        if (a.equalsIgnoreCase(b)) return true;
        return "GENERAL".equalsIgnoreCase(a) || "GENERAL".equalsIgnoreCase(b);
    }

    // ============ 关键词与相似度（包私有，便于单元测试） ============

    /**
     * 提取带权重的词元：
     *  - 标题：英文实词、数字、引号内专名、中文二元组，按类别加权
     *  - 摘要：只取首字母大写的专名与数字（高区分度），套话不进
     *  - 国家名与派生词剔除，避免「同国新闻天然相似」
     */
    static Map<String, Double> extractTokens(String title, String summary, Country country) {
        Map<String, Double> tokens = new LinkedHashMap<>();
        if (title == null || title.isBlank()) return tokens;

        Matcher en = EN_WORD.matcher(title.toLowerCase());
        while (en.find()) {
            String word = normalize(en.group());
            if (word.length() < 3 || EN_STOPWORDS.contains(word)) continue;
            mergeWeight(tokens, word, W_TITLE);
        }

        Matcher num = NUMBER.matcher(title);
        while (num.find()) {
            mergeWeight(tokens, "n:" + num.group(), W_NUMBER);
        }

        // 引号内容（人名/机构名）：换措辞的后续报道只要引用同一人名即可召回
        int quoteTokens = 0;
        Matcher quoted = QUOTED.matcher(title);
        while (quoted.find() && quoteTokens < MAX_QUOTE_TOKENS) {
            String seg = quoted.group(1);
            if (seg.matches("[a-zA-Z0-9 .,'-]+")) {
                Matcher w = QUOTE_EN_WORD.matcher(seg.toLowerCase());
                while (w.find() && quoteTokens < MAX_QUOTE_TOKENS) {
                    String word = normalize(w.group());
                    if (word.length() < 3 || EN_STOPWORDS.contains(word) || word.chars().allMatch(Character::isDigit)) {
                        continue;
                    }
                    mergeWeight(tokens, "q:" + word, W_QUOTED);
                    quoteTokens++;
                }
            } else if (seg.matches("[\\u4e00-\\u9fa5·]+")) {
                for (int i = 0; i + 2 <= seg.length() && quoteTokens < MAX_QUOTE_TOKENS; i++) {
                    mergeWeight(tokens, "q:" + seg.substring(i, i + 2), W_QUOTED);
                    quoteTokens++;
                }
            }
        }

        Matcher cjk = CJK_SEGMENT.matcher(title);
        while (cjk.find()) {
            String segment = cjk.group();
            for (int i = 0; i + 2 <= segment.length(); i++) {
                mergeWeight(tokens, segment.substring(i, i + 2), W_CJK);
            }
        }

        // 摘要：只吃专名与数字。摘要里的普通词汇（"officials said"、"the government"）
        // 每个国家每天都出现，喂进去只会把所有新闻拉成一团。
        if (summary != null && !summary.isBlank()) {
            int added = 0;
            Matcher cap = CAP_WORD.matcher(summary);
            while (cap.find() && added < MAX_SUMMARY_TOKENS) {
                if (isSentenceStart(summary, cap.start())) continue;
                String word = normalize(cap.group().toLowerCase());
                if (word.length() < 3 || EN_STOPWORDS.contains(word)) continue;
                mergeWeight(tokens, word, W_SUMMARY);
                added++;
            }
            Matcher snum = NUMBER.matcher(summary);
            while (snum.find() && added < MAX_SUMMARY_TOKENS) {
                mergeWeight(tokens, "n:" + snum.group(), W_NUMBER);
                added++;
            }
        }

        removeCountryTokens(tokens, country);
        return tokens;
    }

    /** 首字母大写但位于句首的，多半是普通词（"The…"），不作为专名使用 */
    private static boolean isSentenceStart(String text, int index) {
        int i = index - 1;
        while (i >= 0 && Character.isWhitespace(text.charAt(i))) i--;
        if (i < 0) return true;
        char prev = text.charAt(i);
        return prev == '.' || prev == '!' || prev == '?' || prev == '"' || prev == '\u201C' || prev == '\u201D';
    }

    private static void mergeWeight(Map<String, Double> tokens, String token, double weight) {
        if (tokens.getOrDefault(token, 0.0) < weight) {
            tokens.put(token, weight);
        }
    }

    /** 复数与所有格归一：missiles→missile、australia's→australia、sanctions→sanction */
    static String normalize(String word) {
        String w = word;
        if (w.endsWith("'s")) w = w.substring(0, w.length() - 2);
        if (w.length() >= 5 && w.endsWith("s") && !w.endsWith("ss")) {
            w = w.substring(0, w.length() - 1);
        }
        return w;
    }

    /** 国家名本身与派生词不参与相似度计算 */
    private static void removeCountryTokens(Map<String, Double> tokens, Country country) {
        if (country == null) return;
        Set<String> drop = new HashSet<>();
        String nameEn = country.getNameEn();
        if (nameEn != null) {
            for (String part : nameEn.toLowerCase().split("[^a-z]+")) {
                if (part.length() >= 3) drop.add(part);
            }
        }
        String code = country.getCode();
        if (code != null) drop.addAll(DEMONYMS.getOrDefault(code.toUpperCase(), List.of()));
        String nameCn = country.getNameCn();
        if (nameCn != null) {
            for (int i = 0; i + 2 <= nameCn.length(); i++) {
                drop.add(nameCn.substring(i, i + 2));
            }
            if (nameCn.length() == 2) drop.add(nameCn);
        }
        for (String token : drop) {
            tokens.remove(token);
            tokens.remove(normalize(token));
        }
    }

    /** 由词元本身推断权重（事件侧只存词元字符串，不存权重） */
    static double weightOf(String token) {
        if (token.startsWith("q:")) return W_QUOTED;
        if (token.startsWith("n:")) return W_NUMBER;
        if (token.matches("[a-z0-9:'-]+")) return W_TITLE;
        return W_CJK;
    }

    /**
     * 加权 overlap 系数：交集权重 / 较小一侧总权重。
     * 至少共享 2 个词元才算相关——单个中文二元组或年份偶然命中不足以判定同事件。
     */
    static double similarity(Map<String, Double> item, Map<String, Double> event) {
        if (item == null || event == null || item.isEmpty() || event.isEmpty()) return 0;
        double shared = 0;
        int sharedCount = 0;
        for (Map.Entry<String, Double> e : item.entrySet()) {
            Double w = event.get(e.getKey());
            if (w != null) {
                shared += Math.min(e.getValue(), w);
                sharedCount++;
            }
        }
        if (sharedCount < 2) return 0;
        double denom = Math.min(sum(item), sum(event));
        if (denom <= 0) return 0;
        return shared / denom;
    }

    private static double sum(Map<String, Double> tokens) {
        double total = 0;
        for (double w : tokens.values()) total += w;
        return total;
    }

    static Map<String, Double> parseEventTokens(String keywords) {
        if (keywords == null || keywords.isBlank()) return Collections.emptyMap();
        Map<String, Double> tokens = new LinkedHashMap<>();
        for (String token : keywords.split(",")) {
            if (token.isEmpty()) continue;
            mergeWeight(tokens, token, weightOf(token));
        }
        return tokens;
    }

    /** 合并关键词：保留旧词优先（已累计的上下文更重要），总量不超过上限 */
    private String mergeKeywords(String existing, Map<String, Double> tokens) {
        LinkedHashSet<String> merged = new LinkedHashSet<>();
        if (existing != null && !existing.isBlank()) {
            merged.addAll(Arrays.asList(existing.split(",")));
        }
        for (String token : tokens.keySet()) {
            if (merged.size() >= MAX_KEYWORDS) break;
            merged.add(token);
        }
        return String.join(",", merged);
    }

    private static int severityRank(String severity) {
        if (severity == null) return 1;
        return switch (severity.toUpperCase()) {
            case "CRIT" -> 3;
            case "WARN" -> 2;
            default -> 1;
        };
    }

    private static LocalDateTime maxTime(LocalDateTime a, LocalDateTime b) {
        if (a == null) return b;
        if (b == null) return a;
        return a.isAfter(b) ? a : b;
    }

    private static LocalDateTime minTime(LocalDateTime a, LocalDateTime b) {
        if (a == null) return b;
        if (b == null) return a;
        return a.isBefore(b) ? a : b;
    }
}
