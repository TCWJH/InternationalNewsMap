package com.mohong.newsmap.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mohong.newsmap.dto.CreateNewsRequest;
import com.mohong.newsmap.entity.Country;
import com.mohong.newsmap.repository.NewsItemRepository;
import com.mohong.newsmap.util.CountryInference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.*;

/**
 * 新闻采集服务：优先直连 Google News RSS（XML 解析），失败时自动降级到
 * rss2json.com 代理。每 30 分钟执行一次，自动识别国家/分类/严重度并入库。
 *
 * 注意：中国大陆网络环境下 news.google.com 通常不可直连，直连失败会自动
 * 走 rss2json 代理（rss.direct-enabled: false 可强制只用代理）。
 */
@Service
public class NewsFetchService {

    private static final Logger log = LoggerFactory.getLogger(NewsFetchService.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    /** 采集任务互斥锁：单轮接近 interval 时防止下一轮重叠执行 */
    private final AtomicBoolean fetching = new AtomicBoolean(false);

    /** 是否有采集轮在跑（EventBackfillRunner 启动回填前据此避让） */
    public boolean isFetching() {
        return fetching.get();
    }

    /**
     * 直连失败熔断（按主机隔离）：Google News 在本机常年不可达，连续失败后 30 分钟内不再直连；
     * 但 NPR/France24 这些能直连的源不能被 Google 的失败连带熔断，所以按 host 分别记账。
     */
    private final Map<String, Integer> directFailStreak = new ConcurrentHashMap<>();
    private final Map<String, Long> directBlockedUntil = new ConcurrentHashMap<>();
    /** 每个 host 连续被熔断的次数：用于 30min → 2h → 6h 递增退避（与 GDELT 通道同一策略） */
    private final Map<String, Integer> directBlockCount = new ConcurrentHashMap<>();

    /** rss2json 限流标志（由 fetchViaRssProxy 置位，loadFeed 据此退避） */
    private final AtomicBoolean proxyRateLimited = new AtomicBoolean(false);

    /** 代理限流冷却截止时间：冷却期内不再请求代理，省掉每轮 90 秒的无谓等待 */
    private volatile long proxyCooldownUntil = 0L;

    /** 最近一次 HTTP 状态码：httpGet 返回 null 时上层据此区分「限流」与「网络不通」 */
    private volatile int lastHttpStatus = 0;

    /** 最近一次非 200 响应的报文体前 300 字符：用于区分「突发限流」与「账户额度用满」 */
    private volatile String lastErrorBody = "";

    /**
     * 国家源轮转游标：每轮起点后移一位，让额度紧张时段由不同国家轮流出头，
     * 避免固定从 CHINA 开始、排尾的国家在通道不稳时总吃亏。
     */
    private int nextCountryStart = 0;

    @Value("${rss.max-entries-per-feed:10}")
    private int maxEntriesPerFeed;

    @Value("${rss.request-timeout-ms:15000}")
    private int requestTimeoutMs;

    @Value("${rss.delay-between-feeds-ms:2000}")
    private int delayBetweenFeedsMs;

    /** 直连 Google News RSS 开关；false 时仅走 rss2json 代理 */
    @Value("${rss.direct-enabled:true}")
    private boolean directEnabled;

    /** 媒体源（全球新闻）开关：这些源自带真实摘要，是详情页摘要与聚类词元的主要来源 */
    @Value("${rss.global-feeds-enabled:true}")
    private boolean globalFeedsEnabled;

    /** rss2json 可选 API Key：免费额度对突发请求限流，配置后不再触发 */
    @Value("${rss.proxy-api-key:}")
    private String proxyApiKey;

    // ============ GDELT 主聚合层 ============

    private static final String GDELT_API = "https://api.gdeltproject.org/api/v2/doc/doc";

    /** GDELT 官方限流 1 次/5 秒，本地按 8 秒节流（实测 6 秒仍会与共享出口 IP 的其它流量相撞） */
    private static final long GDELT_MIN_INTERVAL_MS = 8000L;

    /** GDELT 慢查询专用超时：实测响应常超 15 秒，全局超时会把可用国家误判为网络失败 */
    private static final int GDELT_TIMEOUT_MS = 30_000;

    /**
     * GDELT 429 基础熔断时长。
     * 注意：GDELT 封锁期内再次请求会【重置服务端封锁时钟】，所以探测频率本身决定恢复速度——
     * 固定 30 分钟探测恰好每半小时把服务端时钟拨回去一次，等于永远锁死（实测 01:47→02:58 三次探测后
     * 服务端封锁超过 1 小时未解）。因此实际熔断时长按连续 429 次数递增：30 分钟 → 2 小时 → 6 小时封顶，
     * 给服务端时钟留出真正的过期窗口。
     */
    private static final long GDELT_COOLDOWN_MS = 30 * 60_000L;
    private static final long GDELT_COOLDOWN_LEVEL2_MS = 2 * 60 * 60_000L;
    private static final long GDELT_COOLDOWN_LEVEL3_MS = 6 * 60 * 60_000L;

    /** GDELT 上次请求时间戳：全局节流（限流按 key/IP 计，不是按国家） */
    private volatile long gdeltLastRequestAt = 0L;

    /** GDELT 熔断：命中限流后整条通道暂停，避免每个国家白等一轮 */
    private volatile long gdeltBlockedUntil = 0L;

    /** GDELT 连续 429 计数：决定本次熔断时长档位；任何一次成功响应即清零 */
    private volatile int gdeltConsecutive429 = 0;

    /** 命中限流后的退避时长（毫秒） */
    @Value("${rss.rate-limit-pause-ms:90000}")
    private long rateLimitPauseMs;

    private final NewsItemRepository newsItemRepository;
    private final NewsService newsService;
    private final FetchHealthService health;

    /**
     * RSS Feed 配置：国家代码 + 检索参数
     * key: 系统国家代码, value: [ISO 2位大写, 搜索关键词模板, GDELT FIPS 10-4 国家码]
     *
     * GDELT（主聚合层）不用关键词，按 sourcecountry:{FIPS} 全量拉取；
     *   注意 GDELT 用的是 FIPS 10-4 码而非 ISO——俄罗斯是 RS、德国是 GM、
     *   澳大利亚是 AS、西班牙是 SP，用 ISO 会直接返回 "Invalid/Unsupported Country"。
     * Google News RSS URL 格式（补充通道）:
     *   https://news.google.com/rss/search?q={keyword}&hl=en&gl={ISO}&ceid={ISO}:en
     * 通过 rss2json.com 代理（第三通道）:
     *   https://api.rss2json.com/v1/api.json?rss_url={encoded_google_rss_url}
     */
    private static final Map<String, String[]> RSS_COUNTRY_MAP = new LinkedHashMap<>();
    static {
        RSS_COUNTRY_MAP.put("CHINA",      new String[]{"CN", "China",         "CH"});
        RSS_COUNTRY_MAP.put("USA",        new String[]{"US", "United States", "US"});
        RSS_COUNTRY_MAP.put("RUSSIA",     new String[]{"RU", "Russia",        "RS"});
        RSS_COUNTRY_MAP.put("JAPAN",      new String[]{"JP", "Japan",         "JA"});
        RSS_COUNTRY_MAP.put("INDIA",      new String[]{"IN", "India",         "IN"});
        RSS_COUNTRY_MAP.put("SOUTHKOREA", new String[]{"KR", "South Korea",   "KS"});
        RSS_COUNTRY_MAP.put("GERMANY",    new String[]{"DE", "Germany",       "GM"});
        RSS_COUNTRY_MAP.put("FRANCE",     new String[]{"FR", "France",        "FR"});
        RSS_COUNTRY_MAP.put("UK",         new String[]{"GB", "United Kingdom","UK"});
        RSS_COUNTRY_MAP.put("ITALY",      new String[]{"IT", "Italy",         "IT"});
        RSS_COUNTRY_MAP.put("SPAIN",      new String[]{"ES", "Spain",         "SP"});
        RSS_COUNTRY_MAP.put("BRAZIL",     new String[]{"BR", "Brazil",        "BR"});
        RSS_COUNTRY_MAP.put("CANADA",     new String[]{"CA", "Canada",        "CA"});
        RSS_COUNTRY_MAP.put("MEXICO",     new String[]{"MX", "Mexico",        "MX"});
        RSS_COUNTRY_MAP.put("AUSTRALIA",  new String[]{"AU", "Australia",     "AS"});
        RSS_COUNTRY_MAP.put("SAUDI",      new String[]{"SA", "Saudi Arabia",  "SA"});
        RSS_COUNTRY_MAP.put("TURKEY",     new String[]{"TR", "Turkey",        "TU"});
        RSS_COUNTRY_MAP.put("EGYPT",      new String[]{"EG", "Egypt",         "EG"});
        RSS_COUNTRY_MAP.put("SOUTHAFRICA",new String[]{"ZA", "South Africa",  "SF"});
        RSS_COUNTRY_MAP.put("ARGENTINA",  new String[]{"AR", "Argentina",     "AR"});
        RSS_COUNTRY_MAP.put("INDONESIA",  new String[]{"ID", "Indonesia",     "ID"});
    }

    /**
     * 媒体源（全球新闻）：与按国家检索的 Google News 不同，这些源给的是"世界上发生了什么"，
     * 而且 RSS description 是**真实正文首段**——Google News 的 description 只是一堆链接，
     * 没有可用的摘要。
     *
     * 本机实测可直连的源（无需代理，不受 rss2json 限流影响），逐个测过可达性与条目数。
     */
    private static final String[][] GLOBAL_FEEDS = {
        {"NPR World",      "https://feeds.npr.org/1004/rss.xml"},
        {"France24",       "https://www.france24.com/en/rss"},
        {"Sky News World", "https://feeds.skynews.com/feeds/rss/world.xml"},
        {"CBS World",      "https://www.cbsnews.com/latest/rss/world"},
        {"LA Times World", "https://www.latimes.com/world-nation/rss2.0.xml"},
        {"Anadolu World",  "https://www.aa.com.tr/en/rss/default?cat=world"},
        // 2026-11-07 补充：GDELT/rss2json/Google 三条上游同时受限时，媒体直连是唯一稳定通道。
        // 韩联社（英语专线，带真实摘要，91 条）；AllAfrica（RDF 格式，非洲本地视角——
        // 肯尼亚/坦桑尼亚等非 21 国正是全球流最缺的供给，经推断兜底落入 GLOBAL）。
        // 实测 2026-11-07：两者均 200 且带 description；Al Jazeera/Guardian/DW/BBC 等本机网络不可达，不收。
        {"Yonhap Newswire", "https://en.yna.co.kr/RSS/news.xml"},
        {"AllAfrica",       "https://allafrica.com/tools/headlines/rdf/latest/headlines.rdf"}
    };

    /**
     * 新闻关键词 → 分类标签（10 主题类 + GENERAL 兜底）。
     * 数组顺序即匹配优先级：题材越具体的类目越靠前，避免"military budget"先命中 ECONOMY 之类。
     * DISASTER 词均很具体（earthquake/typhoon…）放 DEFENSE 后；HEALTH 补 clinical/cancer、
     * TECH 补 "space" 让 "clinical trial"/"space probe" 分别先归 HEALTH/TECH。
     * SPORTS/ENTERTAINMENT 放 JUSTICE 之前：否则 "on court during match" 会因 court 命中司法。
     * 英文关键词统一走词边界正则（见 TAG_PATTERNS），避免子串误伤（import→important 等）。
     */
    private static final String[][] TAG_KEYWORDS = {
        {"TECH",     "tech|ai|a.i.|chip|semiconductor|cyber|digital|quantum|robot|algorithm|blockchain|software|internet|5g|satellite|space|spacecraft|rocket|nasa|spacex|lunar|asteroid|space station|facial recognition|telecom|broadband|outage|smartphone|malware|data breach|crypto|科技|技术|人工智能|芯片|量子|卫星|火箭|航天"},
        {"DEFENSE",  "defense|defence|military|missile|drone|troop|navy|warship|fighter jet|nato|weapon|radar|airstrike|air strike|militant|insurgent|hostage|bomb|combat|artillery|军事|导弹|无人机|军队|武器|国防|军演|防务"},
        {"DISASTER", "earthquake|typhoon|hurricane|flood|wildfire|storm|tsunami|volcan|landslide|drought|blizzard|tornado|cyclone|magnitude|tremor|evacuat|heat wave|heatwave|pollution|air quality|smog|eruption|aftershock|地震|台风|洪水|洪灾|山火|野火|飓风|海啸|火山|泥石流|干旱|龙卷风|风暴|撤离|热浪"},
        {"POLITICS", "politic|election|president|parliament|diplom|summit|treaty|government|minister|embass|senate|sanction|g7|g20|white house|kremlin|ceasefire|coup|midterm|referendum|trilateral|democrat|republican|vote|ballot|immigration|voter|governor|legislat|coalition|政治|选举|总统|政府|外交|峰会|条约|议会|使馆|制裁|停火"},
        {"HEALTH",   "health|disease|virus|vaccine|epidemic|pandemic|hospital|outbreak|covid|flu|measles|cholera|world health|clinical|cancer|infection|respiratory|patient|obesity|mental health|drug|medicine|clinic|surgery|卫生|疫情|病毒|疫苗|疾病|医院|流感|世卫|临床|癌症"},
        {"ENERGY",   "energy|climate|oil|gas|renewable|carbon|nuclear|solar|wind|fossil|petrol|pipeline|refinery|lng|opec|power plant|hydrogen|能源|气候|石油|天然气|电力|电网"},
        {"ECONOMY",  "econom|trade|market|gdp|inflation|stock|bank|financ|currenc|tariff|investment|ipo|central bank|interest rate|recession|fiscal|budget|merger|acquisition|export|import|retail|retailer|business|revenue|profit|earnings|debt|tax|subsidi|loan|bankrupt|layoff|经济|贸易|市场|金融|通胀|央行|利率|衰退|财政|预算|收购"},
        {"SPORTS",   "soccer|football|basketball|tennis|cricket|olympic|fifa|uefa|nba|nfl|nhl|formula 1|f1|grand prix|premier league|la liga|serie a|bundesliga|champions league|world cup|super bowl|wimbledon|tour de france|match|league|cup|tournament|championship|coach|striker|goalkeeper|playoff|medal|golf|athlet|qualifier|grand slam|体育|足球|篮球|网球|奥运|联赛|锦标赛|冠军|教练"},
        {"ENTERTAINMENT", "film|movie|cinema|album|music|singer|actor|actress|hollywood|bollywood|netflix|spotify|grammy|oscar|box office|celebrit|concert|drama|k-pop|rapper|entertain|影视|电影|音乐|专辑|歌手|演员|明星|综艺|演出"},
        {"JUSTICE",  "court|indict|verdict|trial|lawsuit|sues|sued|suing|prosecutor|sentenc|prison|jail|appeal|tribunal|probe|investigat|arrest|charges|charged|bail|corruption|bribe|smuggl|extradit|convict|jailed|scandal|法院|法庭|起诉|判决|审判|诉讼|检察官|逮捕|入狱|上诉|调查|审讯"}
    };

    /**
     * 词干集合：这些关键词按前缀匹配（\bkw\w*），因为它们要么本身就是词干
     * （politic/volcan/evacuat/investigat…，完整词根本不会出现），要么需要覆盖
     * 常见派生（sanction→sanctions/sanctioned、chip→chipmaker、troop 复数等）。
     * 其余英文关键词按完整词匹配 \bkw(?:s|es)?\b（覆盖复数，排除 important/marketing/coupon）。
     */
    private static final Set<String> STEM_KEYWORDS = Set.of(
            "tech", "chip", "robot", "cyber", "vaccin", "health", "petrol",
            "politic", "diplom", "sanction", "econom", "financ", "currenc",
            "embass", "celebrit", "volcan", "flood", "evacuat", "indict",
            "sentenc", "investigat", "arrest", "entertain",
            // 本次补充：需要覆盖派生形的词（bombing/subsidies/legislation/athletes/smuggling/extradited/bankruptcy）
            "bomb", "subsidi", "legislat", "athlet", "smuggl", "extradit", "bankrupt", "insolven");

    /**
     * 每个标签的预编译匹配正则：英文词统一带 \b 起始词边界（修复两类老问题——
     * ① " ai "/" gas " 这类带空格写法在标题开头必然漏匹配；② 句尾标点前漏匹配），
     * 尾部按词干/完整词两种策略；中文保持子串匹配。
     * 含点的缩写（a.i.）\b 无法落在点后，退化为子串匹配。
     */
    private static final List<Map.Entry<String, Pattern>> TAG_PATTERNS = buildTagPatterns();

    private static List<Map.Entry<String, Pattern>> buildTagPatterns() {
        List<Map.Entry<String, Pattern>> list = new ArrayList<>();
        for (String[] mapping : TAG_KEYWORDS) {
            List<String> bounded = new ArrayList<>();
            StringBuilder cn = new StringBuilder();
            for (String kw : mapping[1].split("\\|")) {
                if (kw.matches(".*[\\u4e00-\\u9fa5].*")) {
                    cn.append(Pattern.quote(kw)).append('|');
                } else if (kw.indexOf('.') >= 0) {
                    bounded.add(Pattern.quote(kw));
                } else if (STEM_KEYWORDS.contains(kw)) {
                    bounded.add("\\b" + Pattern.quote(kw) + "\\w*");
                } else {
                    bounded.add("\\b" + Pattern.quote(kw) + "(?:s|es)?\\b");
                }
            }
            String regex = String.join("|", bounded);
            if (cn.length() > 0) {
                String cnRegex = cn.substring(0, cn.length() - 1);
                regex = regex.isEmpty() ? cnRegex : regex + "|" + cnRegex;
            }
            list.add(Map.entry(mapping[0],
                    Pattern.compile(regex, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)));
        }
        return list;
    }

    /**
     * 严重度判定：英文用词边界正则（\b），避免子串误伤——
     * 此前用 contains 匹配，"awARd/softwARe" 命中 war、"skill" 命中 kill、
     * 体育 "striker" 命中 strike，实测当天 48 条危急里约 10 条是这类误报。
     * 中文无词边界，保持子串匹配。
     */
    private static final Pattern CRIT_PATTERN = Pattern.compile(
            "\\b(wars?|attacks?|attacked|crises|crisis|emergencies|emergency|invasions?|explosions?|" +
            "strikes?|terror(?:ism|ists?|s?)|killed|kills|kill|deaths?|death|nuclear)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern WARN_PATTERN = Pattern.compile(
            "\\b(warnings?|warned|warns|tensions?|sanctioned?|sanctions?|disputes?|conflicts?|" +
            "threats?|threatened|threatens?|protests?|protesters|riots?|fraud)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern CRIT_PATTERN_CN = Pattern.compile("战争|袭击|恐怖|爆炸|导弹");
    private static final Pattern WARN_PATTERN_CN = Pattern.compile("紧张|制裁|冲突|抗议|威胁");

    public NewsFetchService(NewsItemRepository newsItemRepository, NewsService newsService,
                            FetchHealthService health) {
        this.newsItemRepository = newsItemRepository;
        this.newsService = newsService;
        this.health = health;
    }

    /**
     * 每 30 分钟采集一次。三条通道按优先级依次执行：
     * ① 媒体源直连（NPR/France24…，真实摘要，归属国需推断）；
     * ② GDELT 主聚合层（全球 21 国覆盖，sourcecountry 直接标注，无摘要）；
     * ③ Google News 直连 → rss2json（补充/兜底，本机 Google 常年不可达时快速熔断）。
     * 任何一段失败都不影响另一段。
     */
    @Scheduled(fixedRateString = "${rss.fetch-interval:1800000}")
    public void fetchNewsPeriodically() {
        if (!fetching.compareAndSet(false, true)) {
            log.warn("PRTS FETCH: 上一轮采集尚未结束，跳过本轮");
            return;
        }
        try {
            log.info("PRTS FETCH: 开始 RSS 定时采集...");
            health.beginRound();
            // 媒体源先跑：它们直连可达、带真实摘要，不该被其它通道的限流拖累。
            // 三个通道互相独立：任一通道的限流/失败只影响自己
            //（rss2json 冷却走 proxyCooldownUntil，直连熔断走 per-host directBlockedUntil），
            // 不存在"某通道限流就提前结束整轮"的逻辑——那会把好通道一起杀掉。
            int mediaNew = globalFeedsEnabled ? fetchGlobalFeeds() : 0;
            int gdeltNew = fetchGdeltFeeds();
            int countryNew = fetchCountryFeeds();
            log.info("PRTS FETCH: RSS 采集完成，共新增 {} 条新闻", mediaNew + gdeltNew + countryNew);
            health.endRound(mediaNew, gdeltNew, countryNew);
        } finally {
            fetching.set(false);
        }
    }

    /**
     * GDELT 主聚合层：按国家（FIPS 码）全量拉取最近 24 小时的英文报道。
     * 国家归属由 GDELT 的 sourcecountry 直接给出（可信度高于标题推断），跳过 CountryInference。
     * 官方限流 1 次/5 秒 → 21 国约 2 分钟跑完一轮；命中 429 则整条通道熔断 30 分钟
     * （封锁期内再请求会重置封锁时钟，重试只会更糟），
     * 因为限流是全局的，逐国退避 90 秒没有任何意义。
     */
    private int fetchGdeltFeeds() {
        if (System.currentTimeMillis() < gdeltBlockedUntil) {
            log.info("PRTS FETCH: GDELT 通道熔断中，本轮跳过");
            return 0;
        }
        int total = 0;
        int failed = 0;
        for (Map.Entry<String, String[]> entry : RSS_COUNTRY_MAP.entrySet()) {
            String systemCode = entry.getKey();
            List<RssItem> items = fetchGdeltCountry(systemCode, entry.getValue()[2]);
            if (items == null) {
                failed++;
                health.recordFailure("GDELT", lastHttpStatus);
                if (System.currentTimeMillis() < gdeltBlockedUntil) break; // 已熔断，停止本轮
                continue;
            }
            health.recordSuccess("GDELT");
            total += processItems(items, systemCode);
        }
        if (total > 0 || failed > 0) {
            log.info("PRTS FETCH: GDELT 通道完成，新增 {} 条（失败 {} 国）", total, failed);
        }
        // world 流：按国家通道跑完且未被熔断时，追加一次不带国家过滤的全量查询。
        // 每轮只多 1 个请求，与 21 个按国家请求共用同一节流与熔断状态。
        if (System.currentTimeMillis() >= gdeltBlockedUntil) {
            total += fetchGdeltWorld();
        }
        return total;
    }

    /**
     * GDELT world 流：sourcelang:eng 全量查询（maxrecords=20，最近 24h）。
     * 与按国家通道的区别：响应自带的 sourcecountry（发稿国全名）用于分流——
     * 命中 21 国的进对应国家树（与按国家通道同语义）；其余（肯尼亚、坦桑尼亚这类
     * 非覆盖国）走 CountryInference 推断，推不出落 GLOBAL。
     * 这正是全球流的第二个上游：按国家通道永远够不到非覆盖国的报道。
     * 429 不在此处累计熔断 strikes：按国家通道的计数器已经承担，双重计数会把熔断推得过狠。
     */
    private int fetchGdeltWorld() {
        long wait = gdeltLastRequestAt + GDELT_MIN_INTERVAL_MS - System.currentTimeMillis();
        if (wait > 0) sleepQuietly(wait);

        String url = GDELT_API
                + "?query=" + URLEncoder.encode("sourcelang:eng", StandardCharsets.UTF_8)
                + "&mode=artlist&maxrecords=20&format=json&sort=datedesc&timespan=1d";
        gdeltLastRequestAt = System.currentTimeMillis();
        String json = httpGet(url, GDELT_TIMEOUT_MS);
        if (json == null) {
            log.warn("PRTS FETCH: GDELT world 查询失败 (status={})", lastHttpStatus);
            health.recordFailure("GDELT·World", lastHttpStatus);
            return 0;
        }
        health.recordSuccess("GDELT·World");
        try {
            List<WorldItem> items = parseGdeltWorldArticles(json);
            return routeWorldItems(items);
        } catch (Exception e) {
            log.warn("PRTS FETCH: GDELT world 解析失败 - {}", e.getMessage());
            return 0;
        }
    }

    /** world 条目分流：sourcecountry 命中 21 国的按国家分组，其余进推断兜底 */
    private int routeWorldItems(List<WorldItem> items) {
        Map<String, List<RssItem>> byCode = new LinkedHashMap<>();
        List<RssItem> unmapped = new ArrayList<>();
        for (WorldItem wi : items) {
            String code = codeForGdeltCountry(wi.sourceCountry());
            if (code != null) {
                byCode.computeIfAbsent(code, k -> new ArrayList<>()).add(wi.item());
            } else {
                unmapped.add(wi.item());
            }
        }
        int total = 0;
        for (Map.Entry<String, List<RssItem>> e : byCode.entrySet()) {
            total += processItems(e.getValue(), e.getKey());
        }
        if (!unmapped.isEmpty()) {
            // 推断得出来的（发稿国不在 21 国、但主体国在）进对应国家树；推不出的落全球流
            total += processGlobalItems(unmapped, "GDELT·World");
        }
        return total;
    }

    /**
     * GDELT sourcecountry 值 → 系统国家代码。
     * GDELT 的国家标识接受 FIPS 10-4 码（US/CH/RS…）与无空格全名（United States→unitedstates）两种，
     * artlist JSON 的 sourcecountry 字段实际返回全名形式（官方 LOOKUP-COUNTRIES.TXT 码表核对）。
     * 匹配键统一小写去非字母，两种形式都收；未命中返回 null（→推断兜底→GLOBAL）。
     */
    static String codeForGdeltCountry(String raw) {
        if (raw == null) return null;
        String norm = raw.toLowerCase().replaceAll("[^a-z]", "");
        if (norm.isEmpty()) return null;
        return GDELT_SOURCECOUNTRY_MAP.get(norm);
    }

    private static final Map<String, String> GDELT_SOURCECOUNTRY_MAP = Map.copyOf(buildGdeltSourcecountryMap());

    private static Map<String, String> buildGdeltSourcecountryMap() {
        // 21 个覆盖国的全名 + FIPS 两种形式；FIPS 与 RSS_COUNTRY_MAP 的 value[2] 一致
        String[][] pairs = {
            {"USA",         "unitedstates|us"},
            {"CHINA",       "china|ch"},
            {"RUSSIA",      "russia|rs"},
            {"JAPAN",       "japan|ja"},
            {"INDIA",       "india|in"},
            {"SOUTHKOREA",  "southkorea|ks"},
            {"GERMANY",     "germany|gm"},
            {"FRANCE",      "france|fr"},
            {"UK",          "unitedkingdom|uk"},
            {"ITALY",       "italy|it"},
            {"SPAIN",       "spain|sp"},
            {"BRAZIL",      "brazil|br"},
            {"CANADA",      "canada|ca"},
            {"MEXICO",      "mexico|mx"},
            {"AUSTRALIA",   "australia|as"},
            {"SAUDI",       "saudiarabia|sa"},
            {"TURKEY",      "turkey|tu"},
            {"EGYPT",       "egypt|eg"},
            {"SOUTHAFRICA", "southafrica|sf"},
            {"ARGENTINA",   "argentina|ar"},
            {"INDONESIA",   "indonesia|id"}
        };
        Map<String, String> m = new HashMap<>();
        for (String[] pair : pairs) {
            for (String alias : pair[1].split("\\|")) {
                m.put(alias, pair[0]);
            }
        }
        return m;
    }

    /**
     * 解析 GDELT world 响应：与 {@link #parseGdeltArticles} 相同的低质过滤（标题 < 30 字符丢弃），
     * 额外保留 sourcecountry 供分流。
     */
    static List<WorldItem> parseGdeltWorldArticles(String json) throws Exception {
        JsonNode articles = MAPPER.readTree(json).path("articles");
        List<WorldItem> result = new ArrayList<>();
        if (!articles.isArray() || articles.isEmpty()) {
            return result;
        }
        for (JsonNode a : articles) {
            String title = a.path("title").asText("").trim();
            if (title.length() < 30) continue;
            result.add(new WorldItem(
                    new RssItem(title, a.path("url").asText(""),
                            a.path("seendate").asText(""), ""),
                    a.path("sourcecountry").asText("")));
        }
        return result;
    }

    /** GDELT world 条目 + 发稿国（包私有静态，便于单测） */
    record WorldItem(RssItem item, String sourceCountry) {}

    /**
     * 拉取单国 GDELT 文章列表。
     * 返回条目列表；无条目返回空列表；网络失败/限流/解析异常返回 null。
     * seendate（UTC 紧凑格式）原样放入 pubDate，由 parsePubDate 统一转东八区。
     */
    private List<RssItem> fetchGdeltCountry(String systemCode, String fips) {
        // 全局节流：限流按 IP 计，不管请求哪个国家都共用同一个间隔
        long wait = gdeltLastRequestAt + GDELT_MIN_INTERVAL_MS - System.currentTimeMillis();
        if (wait > 0) sleepQuietly(wait);

        String url = GDELT_API
                + "?query=" + URLEncoder.encode("sourcelang:eng sourcecountry:" + fips, StandardCharsets.UTF_8)
                + "&mode=artlist&maxrecords=20&format=json&sort=datedesc&timespan=1d";
        gdeltLastRequestAt = System.currentTimeMillis();
        String json = httpGet(url, GDELT_TIMEOUT_MS);
        if (json == null) {
            if (lastHttpStatus == 429) {
                // 封锁期内探测会重置服务端封锁时钟，探测越频繁锁得越死：
                // 连续 429 递增熔断（30min → 2h → 6h），成功一次即清零
                int strikes = Math.min(++gdeltConsecutive429, 3);
                long cooldown = switch (strikes) {
                    case 1 -> GDELT_COOLDOWN_MS;
                    case 2 -> GDELT_COOLDOWN_LEVEL2_MS;
                    default -> GDELT_COOLDOWN_LEVEL3_MS;
                };
                gdeltBlockedUntil = System.currentTimeMillis() + cooldown;
                health.reportGdeltBlockedUntil(gdeltBlockedUntil);
                log.warn("PRTS FETCH: GDELT 限流 (429)，通道熔断 {} 分钟（连续第 {} 次）",
                        cooldown / 60_000, gdeltConsecutive429);
            } else {
                log.warn("PRTS FETCH: GDELT 请求失败 (country={}, status={})", systemCode, lastHttpStatus);
            }
            return null;
        }
        gdeltConsecutive429 = 0;

        try {
            return parseGdeltArticles(json, systemCode);
        } catch (Exception e) {
            log.warn("PRTS FETCH: GDELT 解析失败 (country={}) - {}", systemCode, e.getMessage());
            return null;
        }
    }

    /**
     * 解析 GDELT artlist 响应（包私有静态，便于单测）。
     * 低质过滤：标题 < 30 字符的直接丢弃（转载农场短标题垃圾文）。
     */
    static List<RssItem> parseGdeltArticles(String json, String systemCountryCode) throws Exception {
        JsonNode articles = MAPPER.readTree(json).path("articles");
        if (!articles.isArray() || articles.isEmpty()) {
            log.info("PRTS FETCH: GDELT 无条目 (country={})", systemCountryCode);
            return new ArrayList<>();
        }
        List<RssItem> result = new ArrayList<>();
        for (JsonNode a : articles) {
            String title = a.path("title").asText("").trim();
            if (title.length() < 30) continue;
            result.add(new RssItem(title,
                    a.path("url").asText(""),
                    a.path("seendate").asText(""),
                    ""));
        }
        return result;
    }

    /** 按国家抓 Google News：国家归属来自检索条件，最可靠的一条通道 */
    private int fetchCountryFeeds() {
        List<Map.Entry<String, String[]>> entries = new ArrayList<>(RSS_COUNTRY_MAP.entrySet());
        int n = entries.size();
        int start = Math.floorMod(nextCountryStart, n);
        int total = 0;
        int ok = 0;
        int failed = 0;

        for (int i = 0; i < n; i++) {
            int idx = (start + i) % n;
            Map.Entry<String, String[]> entry = entries.get(idx);
            String systemCode = entry.getKey();
            String isoUpper = entry.getValue()[0];
            String keyword = entry.getValue()[1];

            String googleRssUrl = "https://news.google.com/rss/search?q="
                    + URLEncoder.encode(keyword, StandardCharsets.UTF_8)
                    + "&hl=en&gl=" + isoUpper + "&ceid=" + isoUpper + ":en";

            List<RssItem> items = loadFeed(googleRssUrl, systemCode);
            if (items == null) {
                failed++;
                health.recordFailure("国家·" + systemCode, lastHttpStatus);
                // 失败也要间隔：429 立刻打下一个源只会把整轮全部撞死（实测 21 个源连挂）
                sleepQuietly(delayBetweenFeedsMs);
                continue;
            }
            ok++;
            health.recordSuccess("国家·" + systemCode);
            total += processItems(items, systemCode);
            sleepQuietly(delayBetweenFeedsMs);
        }

        // 每轮起点后移一位：让额度紧张时段轮到不同国家出头（顺序无关，21 国每轮都会跑到）
        nextCountryStart = start + 1;
        health.reportCountryRound(ok, failed);

        if (failed > 0) {
            log.warn("PRTS FETCH: 国家源本轮 {} 个成功 / {} 个失败", ok, failed);
        }
        return total;
    }

    /** 抓媒体源：真实摘要 + 推断国家归属 */
    private int fetchGlobalFeeds() {
        int total = 0;
        for (String[] feed : GLOBAL_FEEDS) {
            List<RssItem> items = loadFeed(feed[1], feed[0]);
            if (items == null) {
                health.recordFailure("媒体·" + feed[0], lastHttpStatus);
                sleepQuietly(delayBetweenFeedsMs);
                continue;
            }
            health.recordSuccess("媒体·" + feed[0]);
            total += processGlobalItems(items, feed[0]);
            sleepQuietly(delayBetweenFeedsMs);
        }
        return total;
    }

    /**
     * 取一个 Feed：直连优先，失败降级代理。
     *
     * 两个实测出来的坑：
     *  - Google News 在本机常年不可达，每个源干等 15 秒超时会把一整轮拖到 6 分钟以上，
     *    所以直连连续失败 2 次就熔断 30 分钟，本轮直接用代理；
     *  - rss2json 免费额度对突发请求限流（返回 "converting new feeds in a very short period"），
     *    一旦命中就退避 90 秒重试一次，仍失败则结束本轮，避免把剩余源全部撞死。
     */
    private List<RssItem> loadFeed(String rssUrl, String name) {
        String host = hostOf(rssUrl);
        boolean blocked = System.currentTimeMillis() < directBlockedUntil.getOrDefault(host, 0L);
        if (directEnabled && !blocked) {
            List<RssItem> direct = fetchDirectRss(rssUrl, name);
            if (direct != null) {
                directFailStreak.remove(host);
                directBlockCount.remove(host);
                return direct;
            }
            int streak = directFailStreak.merge(host, 1, Integer::sum);
            boolean proxyUsable = System.currentTimeMillis() >= proxyCooldownUntil;
            // 代理不可用时没有降级路径，再试第二次只是白等一个连接超时（约 20 秒/轮），
            // 所以首次失败就熔断；代理可用时仍按「连续失败 2 次」判定，避免偶发抖动误熔断。
            if (streak >= 2 || !proxyUsable) {
                int n = directBlockCount.merge(host, 1, Integer::sum);
                long span = directBlockSpan(n);
                directBlockedUntil.put(host, System.currentTimeMillis() + span);
                log.warn("PRTS FETCH: {} 直连失败（连续第 {} 次，代理{}），跳过该源 {} 分钟",
                        host, n, proxyUsable ? "可用" : "不可用", span / 60_000);
            }
        }

        String proxyUrl = buildProxyUrl(rssUrl);
        if (System.currentTimeMillis() < proxyCooldownUntil) {
            // 限流冷却期内直接跳过，避免每个源都白等一次退避
            return null;
        }
        List<RssItem> items = fetchViaRssProxy(proxyUrl, name);
            if (items == null && proxyRateLimited.get()) {
                log.warn("PRTS FETCH: rss2json 限流，退避 {} 秒后重试", rateLimitPauseMs / 1000);
                sleepQuietly(rateLimitPauseMs);
                proxyRateLimited.set(false);
                items = fetchViaRssProxy(proxyUrl, name);
                if (items == null && proxyRateLimited.get()) {
                    log.warn("PRTS FETCH: rss2json 限流未解除，冷却 10 分钟（期间只跳过代理降级，不影响直连与其它通道）");
                    proxyCooldownUntil = System.currentTimeMillis() + 10 * 60_000L;
                    health.reportProxyCooldownUntil(proxyCooldownUntil);
                }
            }
        return items;
    }

    private String buildProxyUrl(String rssUrl) {
        String url = "https://api.rss2json.com/v1/api.json?rss_url="
                + URLEncoder.encode(rssUrl, StandardCharsets.UTF_8);
        if (proxyApiKey != null && !proxyApiKey.isBlank()) {
            url += "&api_key=" + URLEncoder.encode(proxyApiKey, StandardCharsets.UTF_8);
        }
        return url;
    }

    /** 直连熔断时长：30 分钟起步，连续熔断递增到 2 小时、6 小时封顶 */
    static long directBlockSpan(int consecutiveBlocks) {
        if (consecutiveBlocks <= 1) return 30 * 60_000L;
        if (consecutiveBlocks == 2) return 2 * 60 * 60_000L;
        return 6 * 60 * 60_000L;
    }

    private static void sleepQuietly(long ms) {
        if (ms <= 0) return;
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static String hostOf(String url) {
        try {
            String host = URI.create(url).getHost();
            return host == null ? url : host;
        } catch (Exception e) {
            return url;
        }
    }

    /**
     * XML 前处理：去掉 BOM 与文档前后的杂质。
     * Anadolu 的 feed 前面带了多余内容，标准解析器会直接报「前言中不允许有内容」。
     */
    static String sanitizeXml(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        String s = raw;
        if (s.charAt(0) == '\uFEFF') s = s.substring(1);
        int start = s.indexOf('<');
        int end = s.lastIndexOf('>');
        if (start < 0 || end < start) return s;
        return s.substring(start, end + 1);
    }

    /** RSS 条目的通用载体（直连、代理、GDELT 三条通道共用）；包私有便于单测 */
    record RssItem(String title, String link, String pubDate, String description) {}

    /**
     * 直连 Google News RSS（XML 解析）。
     * 返回条目列表；网络失败或解析异常返回 null（由调用方降级到代理）。
     */
    private List<RssItem> fetchDirectRss(String rssUrl, String systemCountryCode) {
        try {
            String xml = httpGet(rssUrl);
            if (xml == null || xml.isEmpty()) {
                log.warn("PRTS FETCH: 直连 RSS 返回空 (feed={})，准备降级到 rss2json", systemCountryCode);
                return null;
            }

            DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
            // XXE 防护：禁用 DTD 与外部实体
            dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            dbf.setFeature("http://xml.org/sax/features/external-general-entities", false);
            dbf.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            dbf.setXIncludeAware(false);
            dbf.setExpandEntityReferences(false);

            Document doc = dbf.newDocumentBuilder().parse(new InputSource(new StringReader(sanitizeXml(xml))));
            NodeList itemNodes = doc.getElementsByTagName("item");

            List<RssItem> result = new ArrayList<>();
            for (int i = 0; i < itemNodes.getLength(); i++) {
                Element el = (Element) itemNodes.item(i);
                String title = textOf(el, "title");
                if (title.isEmpty()) continue;
                // RDF（RSS 1.0，如 AllAfrica）没有 pubDate，日期在 dc:date 里（ISO 8601），
                // parsePubDate 的 IS0_DATE_TIME 分支能直接解析
                String pubDate = textOf(el, "pubDate");
                if (pubDate.isEmpty()) pubDate = textOf(el, "dc:date");
                result.add(new RssItem(title, textOf(el, "link"),
                        pubDate, textOf(el, "description")));
            }

            if (result.isEmpty()) {
                log.warn("PRTS FETCH: 直连 RSS Feed 无条目 (feed={})", systemCountryCode);
            }
            return result;
        } catch (Exception e) {
            log.warn("PRTS FETCH: 直连 RSS 采集 {} 失败 - {}，准备降级到 rss2json", systemCountryCode, e.getMessage());
            return null;
        }
    }

    /**
     * 通过 rss2json.com 代理获取（降级通道）。
     * 返回 JSON：{ "status": "ok", "items": [{ "title", "pubDate", "link", "description" }] }
     * 失败返回 null；命中限流时置位 proxyRateLimited 供调用方退避。
     */
    private List<RssItem> fetchViaRssProxy(String proxyUrl, String systemCountryCode) {
        try {
            String json = httpGet(proxyUrl);
            if (json == null) {
                // 429 有两种成因，处理方式完全不同：
                //  ① 突发限流（短时间请求太密）→ 退避后能恢复；
                //  ② 免费档「可用的 feed 数量」用满 → 任何 feed 都 429，退避无用，只能长期停用。
                if (lastHttpStatus == 429) {
                    String body = lastErrorBody == null ? "" : lastErrorBody;
                    if (body.contains("available feeds")) {
                        proxyRateLimited.set(false);
                        proxyCooldownUntil = System.currentTimeMillis() + 6 * 60 * 60 * 1000L;
                        health.reportProxyCooldownUntil(proxyCooldownUntil);
                        log.warn("PRTS FETCH: rss2json 免费档 feed 名额已用满，代理通道停用 6 小时"
                                + "（直连与 GDELT 不受影响；升级套餐或换账号才能恢复多源代理）");
                        return null;
                    }
                    proxyRateLimited.set(true);
                    log.warn("PRTS FETCH: rss2json 限流 (429)，feed={}", systemCountryCode);
                } else {
                    log.warn("PRTS FETCH: RSS 代理请求返回空 (feed={}, status={})",
                            systemCountryCode, lastHttpStatus);
                }
                return null;
            }

            JsonNode root = MAPPER.readTree(json);
            if (!"ok".equals(root.path("status").asText(""))) {
                String message = root.path("message").asText("unknown");
                if (message.toLowerCase().contains("short period") || message.toLowerCase().contains("api key")) {
                    proxyRateLimited.set(true);
                }
                log.warn("PRTS FETCH: rss2json 返回错误 (feed={}) - {}", systemCountryCode, message);
                return null;
            }

            JsonNode items = root.path("items");
            if (!items.isArray() || items.isEmpty()) {
                log.warn("PRTS FETCH: rss2json Feed 无条目 (feed={})", systemCountryCode);
                return null;
            }

            List<RssItem> result = new ArrayList<>();
            for (JsonNode item : items) {
                String title = item.path("title").asText("");
                if (title.isEmpty()) continue;
                result.add(new RssItem(title, item.path("link").asText(""),
                        item.path("pubDate").asText(""), item.path("description").asText("")));
            }
            return result;
        } catch (Exception e) {
            log.warn("PRTS FETCH: RSS 代理采集 {} 失败 - {}", systemCountryCode, e.getMessage());
            return null;
        }
    }

    /**
     * 处理按国家抓到的条目：截断、去重、分类、落库。
     * 注意：Google News 的 description 是同一事件的链接列表而不是正文，
     * 没有任何可用摘要，这里刻意不写入 summary。
     *
     * 本方法由同类 fetchCountryFeeds() 直接调用（自调用），Spring 事务代理不生效，
     * 因此不加 @Transactional；每条新闻的落库由 NewsService.createNews() 自身事务保证。
     */
    private int processItems(List<RssItem> items, String systemCountryCode) {
        if (items == null || items.isEmpty()) return 0;

        int count = 0;
        int processed = 0;
        for (RssItem item : items) {
            if (processed >= maxEntriesPerFeed) break;
            processed++;

            String title = prepareTitle(item.title());
            if (title == null) continue;
            if (persist(title, null, systemCountryCode, item)) count++;
        }

        if (count > 0) {
            log.info("PRTS FETCH: {} 新增 {} 条新闻", systemCountryCode, count);
        }
        return count;
    }

    /**
     * 处理媒体源条目：与按国家抓取的区别是「先推断主体国，再决定归属」。
     *
     * <p><b>推断不出的不再丢弃，而是落进全球聚合流</b>（{@link Country#GLOBAL}）。
     * 早先的做法是直接跳过——理由是「不用媒体主场国兜底」，怕 CBS 报道伊朗战争被整批塞进美国、
     * 污染美国的事件树与统计。这个顾虑成立，但结论过头了：丢弃让媒体源约 58% 的条目白抓。
     * 全球流提供了第三条路——既不假装属于某个国家，也不浪费这条新闻。
     *
     * <p>那些<B>确实</B>有主体国、只是不在库里 21 国之内（伊朗、以色列等）的新闻，同样落到全球流；
     * 它们在语义上属于「跨国/无单一国家」这一层，与「美联储降息」「OpenAI 发模型」一视同仁。
     */
    private int processGlobalItems(List<RssItem> items, String feedName) {
        if (items == null || items.isEmpty()) return 0;

        int count = 0;
        int processed = 0;
        int toGlobal = 0;
        int duplicates = 0;
        for (RssItem item : items) {
            if (processed >= maxEntriesPerFeed) break;
            processed++;

            String rawTitle = normalizeTitle(item.title());
            if (rawTitle.isEmpty()) continue;
            String summary = cleanSummary(item.description(), rawTitle);
            String title = prepareTitle(item.title());
            if (title == null) {
                duplicates++;
                continue;
            }

            Optional<String> inferred = CountryInference.infer(title, summary);
            String code = inferred.orElse(Country.GLOBAL);
            if (inferred.isEmpty()) toGlobal++;
            if (persist(title, summary, code, item)) count++;
        }

        if (count > 0) {
            log.info("PRTS FETCH: {} 新增 {} 条（其中归入全球流 {} 条，重复 {} 条）",
                    feedName, count, toGlobal, duplicates);
        }
        return count;
    }

    /** 归一 + 截断 + 去重；空标题或已存在时返回 null */
    private String prepareTitle(String rawTitle) {
        String title = normalizeTitle(rawTitle);
        if (title.isEmpty()) return null;
        if (title.length() > 497) title = title.substring(0, 497) + "...";
        if (newsItemRepository.existsByTitle(title)) return null;
        return title;
    }

    /**
     * 媒体源摘要清洗：剥 HTML、去掉与标题重复的前缀、截断。
     * 很多源的 description 以标题开头，留着会在详情页出现「标题 + 标题」。
     */
    private String cleanSummary(String description, String title) {
        String text = stripHtml(description);
        if (text.isEmpty()) return null;
        if (title != null && !title.isEmpty() && text.toLowerCase().startsWith(title.toLowerCase())) {
            text = text.substring(title.length()).trim();
        }
        if (text.isEmpty()) return null;
        return text.length() > 1000 ? text.substring(0, 997) + "..." : text;
    }

    /** 分类、判级、落库；成功返回 true */
    private boolean persist(String title, String summary, String countryCode, RssItem item) {
        LocalDateTime publishedAt = parsePubDate(item.pubDate());
        String timeDesc = formatTimeDesc(publishedAt);
        String combinedText = summary == null ? title : title + " " + summary;

        String tag = detectTag(combinedText);
        if ("GENERAL".equals(tag)) {
            // kNN 兜底会在 createNews 里尝试改判（成功时打 info 日志），这里只留 debug 便于排查
            log.debug("PRTS TAG: 关键词表未命中，尝试 kNN 兜底 - {}", title);
        }
        String severity = detectSeverity(combinedText);

        String link = item.link();
        if (link.length() > 1000) link = link.substring(0, 1000);

        CreateNewsRequest request = new CreateNewsRequest();
        request.setCountryCode(countryCode);
        request.setTitle(title);
        request.setSummary(summary);
        request.setTimeDesc(timeDesc);
        request.setTag(tag);
        request.setSeverity(severity);
        request.setSourceUrl(link);
        // 保留 RSS 真实发布时间，趋势/历史回放/关联分析都依赖它
        request.setPublishedAt(publishedAt);

        try {
            newsService.createNews(request);
            return true;
        } catch (IllegalArgumentException e) {
            log.warn("PRTS FETCH: 创建新闻失败 (country={}) - {}", countryCode, e.getMessage());
            return false;
        }
    }

    // ============ 工具方法 ============

    /** 读取元素内单个子标签的文本内容 */
    private String textOf(Element parent, String tag) {
        NodeList nodes = parent.getElementsByTagName(tag);
        return nodes.getLength() == 0 ? "" : nodes.item(0).getTextContent().trim();
    }

    /** 剥除 HTML 标签与空白，反转义实体，得到纯文本（用于关键词检测） */
    private String stripHtml(String html) {
        if (html == null || html.isEmpty()) return "";
        return unescapeHtml(html.replaceAll("<[^>]*>", " "))
                .replaceAll("\\s+", " ")
                .trim();
    }

    private String httpGet(String urlStr) {
        return httpGet(urlStr, requestTimeoutMs);
    }

    private String httpGet(String urlStr, int timeoutMs) {
        HttpURLConnection conn = null;
        lastHttpStatus = 0;
        try {
            URI uri = new URI(urlStr);
            conn = (HttpURLConnection) uri.toURL().openConnection();
            conn.setConnectTimeout(timeoutMs);
            conn.setReadTimeout(timeoutMs);
            conn.setRequestProperty("User-Agent", "PRTS-NewsMap/1.0 (RSS Reader)");

            int responseCode = conn.getResponseCode();
            lastHttpStatus = responseCode;
            if (responseCode != 200) {
                // 429 与其它非 200 一并走 finally 释放连接，避免长期运行堆积半开连接；
                // 但要点亮报文体，rss2json 的「突发限流」和「免费档 feed 名额用满」都返回 429，
                // 只能靠 message 区分（前者退避后能恢复，后者永远不可用）。
                lastErrorBody = readErrorBody(conn);
                log.warn("PRTS FETCH: HTTP {} (url={})", responseCode, urlStr.substring(0, Math.min(80, urlStr.length())));
                return null;
            }

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line).append("\n");
                }
                return sb.toString();
            }
        } catch (Exception e) {
            log.warn("PRTS FETCH: HTTP 请求失败 - {}", e.getMessage());
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    /** 读取错误响应体（最多 300 字节），失败返回空串 */
    private static String readErrorBody(HttpURLConnection conn) {
        try (java.io.InputStream es = conn.getErrorStream()) {
            if (es == null) return "";
            return new String(es.readNBytes(300), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    private String normalizeTitle(String title) {
        // RSS 标题常带 HTML 实体（&amp; &quot; &#39; ...），先反转义再截来源后缀
        String normalized = unescapeHtml(title.trim());
        int lastDash = normalized.lastIndexOf(" - ");
        if (lastDash > 0 && (normalized.length() - lastDash - 3) <= 30) {
            normalized = normalized.substring(0, lastDash).trim();
        }
        return normalized;
    }

    /**
     * HTML 实体反转义（包私有静态，便于单测）。
     * 只处理常见命名实体与数字实体，不引第三方库——
     * 标题来源是受信任的 RSS XML，这里追求的是展示正确而非防御性解析。
     */
    static String unescapeHtml(String text) {
        if (text == null || text.isEmpty() || text.indexOf('&') < 0) return text;
        String out = text
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&apos;", "'")
                .replace("&#39;", "'")
                .replace("&nbsp;", " ")
                .replace("&ldquo;", "\u201C")
                .replace("&rdquo;", "\u201D")
                .replace("&lsquo;", "\u2018")
                .replace("&rsquo;", "\u2019")
                .replace("&mdash;", "\u2014")
                .replace("&ndash;", "\u2013")
                .replace("&hellip;", "\u2026");
        // 数字实体：&#123; 与 &#x1F600;（先处理已知的 &#39;，这里兜底其余）
        out = decodeNumericEntities(out);
        return out;
    }

    private static final Pattern DEC_ENTITY = Pattern.compile("&#(\\d+);");
    private static final Pattern HEX_ENTITY = Pattern.compile("&#x([0-9a-fA-F]+);");

    /** 十进制/十六进制数字实体 → 字符；非法或超范围的保持原文 */
    private static String decodeNumericEntities(String text) {
        text = decodeNumeric(text, DEC_ENTITY, 10);
        return decodeNumeric(text, HEX_ENTITY, 16);
    }

    private static String decodeNumeric(String text, Pattern pattern, int radix) {
        Matcher matcher = pattern.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            String replacement = matcher.group();
            try {
                int code = Integer.parseInt(matcher.group(1), radix);
                if (Character.isValidCodePoint(code) && code > 0) {
                    replacement = new String(Character.toChars(code));
                }
            } catch (NumberFormatException ignored) {
                // 保持原文
            }
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    /**
     * 解析发布时间并转换为东八区。
     * GDELT 为 UTC 紧凑格式："20261105T071500Z"（个别记录用空格分隔）；
     * 直连 Google RSS 为 RFC 822 格式："Wed, 04 Nov 2026 08:00:00 GMT"；
     * rss2json 为 UTC 文本："2026-06-11 12:26:29"。解析失败返回 null。
     */
    /** 包私有静态：便于单元测试（无实例状态依赖） */
    static LocalDateTime parsePubDate(String pubDate) {
        if (pubDate == null || pubDate.isEmpty()) return null;
        // GDELT 紧凑格式无歧义，放最前；容错把空格分隔的变体归一成 T 分隔
        String compact = pubDate.trim();
        if (compact.length() == 16 && compact.charAt(8) == ' ') {
            compact = compact.substring(0, 8) + 'T' + compact.substring(9);
        }
        try {
            LocalDateTime utc = LocalDateTime.parse(compact,
                    DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'"));
            return utc.atZone(ZoneOffset.UTC)
                    .withZoneSameInstant(ZoneId.of("Asia/Shanghai"))
                    .toLocalDateTime();
        } catch (Exception ignored) {
        }
        try {
            // RFC 822 / 1123（直连 Google RSS 原生格式）
            ZonedDateTime zdt = ZonedDateTime.parse(pubDate, DateTimeFormatter.RFC_1123_DATE_TIME);
            return zdt.withZoneSameInstant(ZoneId.of("Asia/Shanghai")).toLocalDateTime();
        } catch (Exception ignored) {
        }
        try {
            LocalDateTime utc = LocalDateTime.parse(pubDate,
                    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
            return utc.atZone(ZoneOffset.UTC)
                    .withZoneSameInstant(ZoneId.of("Asia/Shanghai"))
                    .toLocalDateTime();
        } catch (Exception e) {
            try {
                // ISO 格式回退（自带时区偏移；须解析为带时区类型，
                // 若用 LocalDateTime.parse 会直接丢弃偏移量导致时间失真）
                return ZonedDateTime.parse(pubDate, DateTimeFormatter.ISO_DATE_TIME)
                        .withZoneSameInstant(ZoneId.of("Asia/Shanghai"))
                        .toLocalDateTime();
            } catch (Exception e2) {
                log.warn("PRTS FETCH: 无法解析发布时间: {}", pubDate);
                return null;
            }
        }
    }

    /**
     * 由真实发布时间计算相对时间描述（入库兜底值；
     * 展示时 NewsService 会根据 publishedAt 动态重算，避免时间凝固）。
     */
    private String formatTimeDesc(LocalDateTime published) {
        if (published == null) return "刚刚";
        long minutes = ChronoUnit.MINUTES.between(published, LocalDateTime.now());
        if (minutes < 1) return "刚刚";
        if (minutes < 60) return minutes + "分钟前";
        long hours = minutes / 60;
        if (hours < 24) return hours + "小时前";
        long days = hours / 24;
        if (days < 30) return days + "天前";
        return "30天前+";
    }

    /** 包私有静态：仅依赖 TAG_PATTERNS，便于单元测试直接调用 */
    static String detectTag(String text) {
        if (text == null || text.isEmpty()) {
            return "GENERAL";
        }
        for (Map.Entry<String, Pattern> entry : TAG_PATTERNS) {
            if (entry.getValue().matcher(text).find()) {
                return entry.getKey();
            }
        }
        return "GENERAL";
    }

    /** 严重度判定（包私有静态，便于单测）：危急 > 警告 > 稳定 */
    static String detectSeverity(String text) {
        if (text == null || text.isEmpty()) return "STBL";
        if (CRIT_PATTERN.matcher(text).find() || CRIT_PATTERN_CN.matcher(text).find()) return "CRIT";
        if (WARN_PATTERN.matcher(text).find() || WARN_PATTERN_CN.matcher(text).find()) return "WARN";
        return "STBL";
    }
}
