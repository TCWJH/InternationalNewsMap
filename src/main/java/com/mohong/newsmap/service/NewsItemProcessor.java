package com.mohong.newsmap.service;

import com.mohong.newsmap.config.SseBroadcaster;
import com.mohong.newsmap.dto.CreateNewsRequest;
import com.mohong.newsmap.entity.Country;
import com.mohong.newsmap.repository.NewsItemRepository;
import com.mohong.newsmap.util.CountryInference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * 采集条目的内容处理与入库：标题归一/去重、摘要清洗、关键词分类、
 * 严重度判定、发布时间解析、落库。
 */
@Service
public class NewsItemProcessor {

    private static final Logger log = LoggerFactory.getLogger(NewsItemProcessor.class);

    @Value("${rss.max-entries-per-feed:10}")
    private int maxEntriesPerFeed;

    private final NewsItemRepository newsItemRepository;
    private final NewsService newsService;
    private final SseBroadcaster sseBroadcaster;

    /**
     * 本轮采集各国新增条数：轮末汇总成一条 batch 广播。
     * 逐条广播 created:id 会让客户端每轮重拉 N 次全量数据，这里改成"一轮一条"。
     */
    private final Map<String, Integer> roundNewByCountry = new ConcurrentHashMap<>();

    public NewsItemProcessor(NewsItemRepository newsItemRepository, NewsService newsService,
                             SseBroadcaster sseBroadcaster) {
        this.newsItemRepository = newsItemRepository;
        this.newsService = newsService;
        this.sseBroadcaster = sseBroadcaster;
    }

    /** 采集轮开始：清空上一轮的分国计数 */
    public void beginRound() {
        roundNewByCountry.clear();
    }

    /**
     * 采集轮结束：若本轮有新增，汇总广播一次 batch。
     * 载荷形如 batch:CHINA=3,USA=5，客户端据此只失效受影响的国家缓存。
     */
    public void finishRound() {
        if (roundNewByCountry.isEmpty()) {
            return;
        }
        Map<String, Integer> snapshot = new TreeMap<>(roundNewByCountry);
        roundNewByCountry.clear();
        sseBroadcaster.broadcastBatch(snapshot);
        log.info("SSE: 本轮新增 {} 条，按国家汇总广播一次（替代逐条推送）", snapshot.values().stream()
                .mapToInt(Integer::intValue).sum());
    }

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

    /**
     * 处理按国家抓到的条目：截断、去重、分类、落库。
     * 注意：Google News 的 description 是同一事件的链接列表而不是正文，
     * 没有任何可用摘要，这里刻意不写入 summary。
     *
     * 本方法由 fetch 通道直接调用（跨 Bean 调用走代理，事务由 NewsService.createNews() 自身保证）。
     */
    public int processItems(List<RssItem> items, String systemCountryCode) {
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
    public int processGlobalItems(List<RssItem> items, String feedName) {
        if (items == null || items.isEmpty()) return 0;

        int count = 0;
        int processed = 0;
        int toGlobal = 0;
        int duplicates = 0;
        for (RssItem item : items) {
            if (processed >= maxEntriesPerFeed) break;
            processed++;

            String rawTitle = RssTextUtil.normalizeTitle(item.title());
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
        String title = RssTextUtil.normalizeTitle(rawTitle);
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
        String text = RssTextUtil.stripHtml(description);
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
            // notify=false：采集通道不逐条广播，改由 finishRound() 轮末汇总一次
            newsService.createNews(request, false);
            roundNewByCountry.merge(countryCode, 1, Integer::sum);
            return true;
        } catch (IllegalArgumentException e) {
            log.warn("PRTS FETCH: 创建新闻失败 (country={}) - {}", countryCode, e.getMessage());
            return false;
        }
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
