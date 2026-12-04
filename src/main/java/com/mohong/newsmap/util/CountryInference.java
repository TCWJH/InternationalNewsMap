package com.mohong.newsmap.util;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 国家推断：从标题+摘要中判断这条新闻属于哪个国家。
 *
 * 为什么需要它：Google News 的按国家检索天然带归属，但媒体源（NPR World、France24）
 * 是"全球新闻"，一条新闻属于哪国必须从文本里判断。只覆盖库里已有的 21 个国家——
 * 认不出来的（如伊朗、以色列，库里没有这些国家；或美联储、OpenAI 这类本身无国名的议题）
 * 返回空，由调用方归入全球聚合流（{@code Country.GLOBAL}），**不硬塞给某个国家**。
 *
 * 判定规则：按别名命中次数打分（标题权重高于摘要），同分取文中出现更早的；
 * 全部未命中返回空。
 *
 * <p>别名表除了国名/首都/领导人，还收了高信号机构与交易所指数（美联储、华尔街、
 * 日本央行、唐宁街、日经…）——财经与科技新闻常常通篇不出现国名，只出现机构。
 * 这类词必须是**专指某国**的；像 EU / NATO / OPEC / ECB 这种跨国组织刻意不收，
 * 收了会把跨国议题错判成某一个国家。
 */
public final class CountryInference {

    private CountryInference() {}

    /** 国家代码 → 别名正则（已带词边界，避免 india 命中 indiana、us 命中 us 等） */
    private static final Map<String, Pattern> ALIASES = buildAliases();

    /**
     * 标题前缀 → 国家代码（AllAfrica 风格："Kenya: xxx" / "Egypt: xxx"）。
     * 只收系统里已有的 21 国；肯尼亚、马拉维这类不在库里的国家保持 GLOBAL（设计内行为）。
     * "Africa:" / "World:" / "Analysis:" 等非国家前缀天然不在表里，不会误命中。
     */
    private static final Map<String, String> TITLE_PREFIX = Map.ofEntries(
            Map.entry("china", "CHINA"),
            Map.entry("united states", "USA"), Map.entry("us", "USA"), Map.entry("usa", "USA"),
            Map.entry("russia", "RUSSIA"),
            Map.entry("japan", "JAPAN"),
            Map.entry("india", "INDIA"),
            Map.entry("south korea", "SOUTHKOREA"), Map.entry("korea", "SOUTHKOREA"),
            Map.entry("germany", "GERMANY"),
            Map.entry("france", "FRANCE"),
            Map.entry("uk", "UK"), Map.entry("united kingdom", "UK"), Map.entry("britain", "UK"),
            Map.entry("italy", "ITALY"),
            Map.entry("spain", "SPAIN"),
            Map.entry("brazil", "BRAZIL"),
            Map.entry("canada", "CANADA"),
            Map.entry("mexico", "MEXICO"),
            Map.entry("australia", "AUSTRALIA"),
            Map.entry("saudi arabia", "SAUDI"), Map.entry("saudi", "SAUDI"),
            Map.entry("turkey", "TURKEY"), Map.entry("turkiye", "TURKEY"),
            Map.entry("egypt", "EGYPT"),
            Map.entry("south africa", "SOUTHAFRICA"),
            Map.entry("argentina", "ARGENTINA"),
            Map.entry("indonesia", "INDONESIA"));

    /** 标题开头 "国家名: " 模式：前缀 2-30 个字母/空格 + 冒号，后面必须跟空格（排除 "U.S." 这类含点缩写里的冒号场景） */
    private static final Pattern PREFIX_PATTERN = Pattern.compile("^([A-Za-z][A-Za-z ]{1,29}): ");

    private static Map<String, Pattern> buildAliases() {
        Map<String, List<String>> raw = new LinkedHashMap<>();
        raw.put("CHINA", List.of("china", "chinese", "beijing", "shanghai", "xi jinping",
                "pboc", "people's bank of china"));
        // 注意：不要用裸 us —— 会命中句中的代词 us；只认大写缩写与全称
        raw.put("USA", List.of("united states", "u\\.s\\.", "america", "american", "washington", "pentagon",
                "white house", "federal reserve", "!Fed(?!\\s+up\\b)", "wall street", "silicon valley",
                "capitol hill", "nasa", "!Trump"));
        raw.put("RUSSIA", List.of("russia", "russian", "moscow", "kremlin", "putin"));
        raw.put("JAPAN", List.of("japan", "japanese", "tokyo", "bank of japan", "boj", "nikkei"));
        raw.put("INDIA", List.of("india", "indian", "new delhi", "delhi", "modi", "reserve bank of india"));
        raw.put("SOUTHKOREA", List.of("south korea", "korea", "korean", "seoul", "bank of korea", "kospi"));
        raw.put("GERMANY", List.of("germany", "german", "berlin", "bundesbank", "bundestag", "frankfurt"));
        raw.put("FRANCE", List.of("france", "french", "paris", "macron", "elysee", "élysée"));
        raw.put("UK", List.of("britain", "british", "united kingdom", "london", "england", "scotland", "wales",
                "u\\.k\\.", "downing street", "westminster", "bank of england"));
        raw.put("ITALY", List.of("italy", "italian", "rome"));
        raw.put("SPAIN", List.of("spain", "spanish", "madrid"));
        raw.put("BRAZIL", List.of("brazil", "brazilian", "brasilia", "lula", "bolsonaro"));
        raw.put("CANADA", List.of("canada", "canadian", "ottawa", "trudeau", "carney", "bank of canada"));
        raw.put("MEXICO", List.of("mexico", "mexican", "mexico city"));
        raw.put("AUSTRALIA", List.of("australia", "australian", "canberra", "sydney", "melbourne"));
        raw.put("SAUDI", List.of("saudi", "riyadh", "aramco"));
        raw.put("TURKEY", List.of("turkey", "turkish", "ankara", "istanbul", "erdogan"));
        raw.put("EGYPT", List.of("egypt", "egyptian", "cairo"));
        // 不能用裸 africa，否则「非洲某国」会被误判成南非
        raw.put("SOUTHAFRICA", List.of("south africa", "johannesburg", "cape town"));
        raw.put("ARGENTINA", List.of("argentina", "argentine", "argentinian", "buenos aires"));
        raw.put("INDONESIA", List.of("indonesia", "indonesian", "jakarta"));

        Map<String, Pattern> patterns = new LinkedHashMap<>();
        raw.forEach((code, terms) -> {
            StringBuilder sb = new StringBuilder();
            for (String t : terms) {
                // 前导 ! 表示这个词必须大小写敏感：Fed（美联储）不能命中 "he fed the dog"，
                // 用 (?-i:...) 局部关掉整条正则的 CASE_INSENSITIVE，不用为它另建一张表
                boolean caseSensitive = t.startsWith("!");
                String term = caseSensitive ? t.substring(1) : t;
                String piece;
                if (term.indexOf('.') >= 0) {
                    // "u.s." / "u.k." 以点结尾，尾部 \b 无法成立（点和空格都不是单词字符），
                    // 只能用前置的「前面不是字母数字」来界定
                    piece = "(?<![a-z0-9])" + term;
                } else {
                    piece = "\\b" + term + "\\b";
                }
                if (sb.length() > 0) sb.append('|');
                sb.append(caseSensitive ? "(?-i:" + piece + ")" : piece);
            }
            patterns.put(code, Pattern.compile(sb.toString(), Pattern.CASE_INSENSITIVE));
        });
        return Map.copyOf(patterns);
    }

    /**
     * 推断国家代码。
     *
     * 两段式：**先只看标题**，标题命中就以此为准；标题没有任何国名才退到摘要。
     * 为什么不能把标题和摘要的命中次数相加：实测「How other countries are reacting to
     * the U.S. election results」这条美国新闻，摘要里"Spain"出现了好几次，
     * 相加后会被判成西班牙——而标题里的国名才是这条新闻的主角。
     *
     * @param title   标题（决定归属）
     * @param summary 摘要（仅在标题无信号时兜底）
     * @return 国家代码；无法判断时返回空（调用方应归入全球流，而不是丢弃）
     */
    public static Optional<String> infer(String title, String summary) {
        String t = title == null ? "" : title;
        // AllAfrica 等源的标题带 "国家名: " 前缀，这是最强的归属信号，优先于正文词频
        Optional<String> byPrefix = byTitlePrefix(t);
        if (byPrefix.isPresent()) return byPrefix;
        Optional<String> fromTitle = bestMatch(t);
        if (fromTitle.isPresent()) return fromTitle;
        return bestMatch(summary == null ? "" : summary);
    }

    /** "Kenya: xxx" 式标题前缀匹配；前缀不在国家表里（如 "Africa:"）返回空，交给正文推断 */
    private static Optional<String> byTitlePrefix(String title) {
        Matcher m = PREFIX_PATTERN.matcher(title);
        if (!m.find()) return Optional.empty();
        return Optional.ofNullable(TITLE_PREFIX.get(m.group(1).trim().toLowerCase()));
    }

    /** 在单段文本里找命中最多的国家；同分取出现更早的 */
    private static Optional<String> bestMatch(String text) {
        if (text.isEmpty()) return Optional.empty();

        String bestCode = null;
        int bestScore = 0;
        int bestFirstIndex = Integer.MAX_VALUE;

        for (Map.Entry<String, Pattern> entry : ALIASES.entrySet()) {
            int hits = count(entry.getValue(), text);
            if (hits == 0) continue;
            int first = firstIndex(entry.getValue(), text);
            if (hits > bestScore || (hits == bestScore && first < bestFirstIndex)) {
                bestCode = entry.getKey();
                bestScore = hits;
                bestFirstIndex = first;
            }
        }
        return Optional.ofNullable(bestCode);
    }

    private static int count(Pattern p, String text) {
        if (text.isEmpty()) return 0;
        Matcher m = p.matcher(text);
        int n = 0;
        while (m.find()) n++;
        return n;
    }

    private static int firstIndex(Pattern p, String text) {
        if (text.isEmpty()) return -1;
        Matcher m = p.matcher(text);
        return m.find() ? m.start() : -1;
    }
}
