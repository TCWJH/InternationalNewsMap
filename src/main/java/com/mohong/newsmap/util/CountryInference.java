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
 * 认不出来的（如伊朗、以色列，库里没有这些国家）直接丢弃，不硬塞给某个国家。
 *
 * 判定规则：按别名命中次数打分（标题权重高于摘要），同分取文中出现更早的；
 * 全部未命中返回空，由调用方跳过。
 */
public final class CountryInference {

    private CountryInference() {}

    /** 国家代码 → 别名正则（已带词边界，避免 india 命中 indiana、us 命中 us 等） */
    private static final Map<String, Pattern> ALIASES = buildAliases();

    private static Map<String, Pattern> buildAliases() {
        Map<String, List<String>> raw = new LinkedHashMap<>();
        raw.put("CHINA", List.of("china", "chinese", "beijing", "shanghai", "xi jinping"));
        // 注意：不要用裸 us —— 会命中句中的代词 us；只认大写缩写与全称
        raw.put("USA", List.of("united states", "u\\.s\\.", "america", "american", "washington", "pentagon", "white house"));
        raw.put("RUSSIA", List.of("russia", "russian", "moscow", "kremlin", "putin"));
        raw.put("JAPAN", List.of("japan", "japanese", "tokyo"));
        raw.put("INDIA", List.of("india", "indian", "new delhi", "delhi", "modi"));
        raw.put("SOUTHKOREA", List.of("south korea", "korea", "korean", "seoul"));
        raw.put("GERMANY", List.of("germany", "german", "berlin"));
        raw.put("FRANCE", List.of("france", "french", "paris", "macron"));
        raw.put("UK", List.of("britain", "british", "united kingdom", "london", "england", "scotland", "wales", "u\\.k\\."));
        raw.put("ITALY", List.of("italy", "italian", "rome"));
        raw.put("SPAIN", List.of("spain", "spanish", "madrid"));
        raw.put("BRAZIL", List.of("brazil", "brazilian", "brasilia", "lula", "bolsonaro"));
        raw.put("CANADA", List.of("canada", "canadian", "ottawa", "trudeau", "carney"));
        raw.put("MEXICO", List.of("mexico", "mexican", "mexico city"));
        raw.put("AUSTRALIA", List.of("australia", "australian", "canberra", "sydney", "melbourne"));
        raw.put("SAUDI", List.of("saudi", "riyadh"));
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
                if (sb.length() > 0) sb.append('|');
                if (t.indexOf('.') >= 0) {
                    // "u.s." / "u.k." 以点结尾，尾部 \b 无法成立（点和空格都不是单词字符），
                    // 只能用前置的「前面不是字母数字」来界定
                    sb.append("(?<![a-z0-9])").append(t);
                } else {
                    sb.append("\\b").append(t).append("\\b");
                }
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
     * @return 国家代码；无法判断时返回空
     */
    public static Optional<String> infer(String title, String summary) {
        String t = title == null ? "" : title;
        Optional<String> fromTitle = bestMatch(t);
        if (fromTitle.isPresent()) return fromTitle;
        return bestMatch(summary == null ? "" : summary);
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
