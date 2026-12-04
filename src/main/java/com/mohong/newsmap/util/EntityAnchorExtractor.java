package com.mohong.newsmap.util;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 实体锚点抽取：从事件标题里抽出「强区分实体」key，供跨事件对齐做硬门判定。
 *
 * <p>为什么需要它：上次跨国家词面聚类失败的根因是「各国都有选举」这类标题共享大量普通词。
 * 只有专名（Donald Trump / North Korea）、机构缩写（NATO / FBI）和具体数字（Boeing 737）
 * 才具备「同一事件」的判别力，因此把锚点作为合并的硬门，而不是加分项。
 *
 * <p>规则法而非 NER 模型：新闻标题本身就是实体最密集的文本，连续大写序列已能覆盖绝大多数专名；
 * 引入 NER 会带来模型依赖与中文分词问题，收益不成正比。代价见 docs 第七节已知局限。
 */
public final class EntityAnchorExtractor {

    private EntityAnchorExtractor() {}

    /** 单个标题最多保留的锚点数：过多会让硬门形同虚设（随便两个事件都能命中一个） */
    private static final int MAX_ANCHORS = 10;

    /** 引号内专名："..." '...' “...” ‘...’ */
    private static final Pattern QUOTED = Pattern.compile("[\"'“”‘’]([^\"'“”‘’]{3,40})[\"'“”‘’]");

    /** 词：字母开头，允许内部连字符、撇号、点（U.S.、Al-Assad、O'Brien） */
    private static final Pattern WORD = Pattern.compile("[A-Za-z][A-Za-z'’.-]*[A-Za-z]|[A-Za-z]");

    /** 3~4 位数字：型号/编号有区分度（737、A320），年份没有（2026 几乎出现在所有新闻里） */
    private static final Pattern NUMBER = Pattern.compile("(?<![A-Za-z0-9])(\\d{3,4})(?![A-Za-z0-9])");

    /** 标题末尾的来源后缀：" - BBC News" / " | Reuters" */
    private static final Pattern SOURCE_SUFFIX = Pattern.compile("\\s+[-–—|]\\s+[^-–—|]{2,40}$");

    /**
     * 高频率、零区分度的词（小写比较）。
     * 只挡「单独成锚点」的情况，多词序列（"prime minister"）会整体判停用。
     */
    private static final Set<String> STOP = Set.copyOf(List.of(
        "the", "a", "an", "and", "or", "but", "for", "with", "from", "into", "over", "after", "before",
        "under", "about", "as", "at", "by", "in", "on", "of", "to", "up", "out", "off", "amid", "despite",
        "during", "against", "between", "across", "around", "near", "since", "until", "within", "without",
        "says", "said", "say", "told", "tells", "warns", "warn", "warns", "urges", "urge", "calls", "call",
        "seeks", "seek", "plans", "plan", "faces", "face", "hits", "hit", "cuts", "cut", "ends", "end",
        "new", "latest", "update", "updates", "breaking", "exclusive", "analysis", "opinion", "report",
        "reports", "review", "explainer", "live", "video", "photos", "watch",
        "could", "would", "should", "may", "might", "will", "can", "must", "not", "no", "more", "most",
        "than", "that", "this", "these", "those", "it", "its", "his", "her", "their", "our", "my",
        "we", "they", "he", "she", "you", "i", "what", "why", "how", "when", "where", "who", "which",
        "while", "still", "just", "now", "today", "yesterday", "tomorrow", "week", "month", "year",
        "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday",
        "first", "second", "third", "last", "next", "one", "two", "three", "four", "five", "six",
        "seven", "eight", "nine", "ten", "dozens", "hundreds", "thousands", "millions",
        "top", "key", "major", "big", "small", "high", "low", "former", "current", "acting",
        "official", "officials", "government", "governments", "world", "global", "international",
        "national", "local", "state", "country", "countries", "people", "news", "media", "press",
        "day", "days", "time", "times", "case", "part", "start", "amid", "ahead", "back", "down",
        "rise", "rise", "falls", "fall", "rising", "falling", "surge", "surges", "drop", "drops",
        "chief", "head", "leader", "leaders", "minister", "ministers", "president", "presidents",
        "prime", "secretary", "director", "spokesman", "spokesperson", "spokeswoman", "ai", "ceo",
        "un", "who", "wto", "imf", "g7", "g20", "eu", "united", "states", "nations"
    ));

    /**
     * 允许从短语**尾部**剥离的动词/虚词（"Trump says" → "trump"）。
     * 必须单独成表：STOP 里有 "un"，若拿它剥尾部，"Kim Jong Un" 会被削成 "kim jong"。
     */
    private static final Set<String> TRAILING = Set.of(
        "says", "said", "warns", "warn", "urges", "urge", "calls", "call", "seeks", "seek",
        "plans", "plan", "faces", "face", "hits", "hit", "cuts", "cut", "ends", "end",
        "rises", "rise", "falls", "fall", "drops", "drop", "wins", "win", "loses", "lose",
        "meets", "met", "visits", "visited", "signs", "signed", "backs", "back",
        "reports", "reported", "confirms", "confirmed", "denies", "denied", "rejects", "rejected"
    );

    /**
     * 国家名派生词：一律不作为锚点。
     *
     * <p>原因：跨国家对齐的候选本来就是「不同国家视角」，国家名是双方的共同背景而非区分点；
     * 若把 "china" 当锚点，「各国对华政策」这类完全不同的事件会轻易命中硬门。
     * 与 {@link CountryInference} 的别名表保持同步，但这里比对的是**完整短语**，
     * 所以 "north korea" 不会被 "korea" 误剔。
     */
    private static final Set<String> COUNTRY_DERIVED = Set.copyOf(List.of(
        "china", "chinese", "america", "american", "americans",
        "russia", "russian", "russians", "japan", "japanese", "india", "indian", "indians",
        "korea", "korean", "germany", "german", "germans",
        "france", "french", "britain", "british", "uk", "u.k", "england", "english", "scotland",
        "wales", "italy", "italian", "spain", "spanish", "brazil", "brazilian", "canada",
        "canadian", "mexico", "mexican", "australia", "australian", "saudi",
        "turkey", "turkish", "egypt", "egyptian",
        "argentina", "argentine", "argentinian", "indonesia", "indonesian"
    ));

    /** 抽取结果：锚点集合（已去重、保序、有小写化） */
    public static Set<String> extract(String title) {
        if (title == null || title.isBlank()) return Set.of();

        String text = SOURCE_SUFFIX.matcher(title).replaceAll("");
        Set<String> anchors = new LinkedHashSet<>();

        Matcher q = QUOTED.matcher(text);
        while (q.find() && anchors.size() < MAX_ANCHORS) {
            List<String> words = normalizeWords(q.group(1));
            String phrase = joinUseful(words);
            if (phrase != null) anchors.add(phrase);
        }

        Matcher m = WORD.matcher(text);
        List<String> seq = new ArrayList<>();
        int lastEnd = -1;
        while (m.find()) {
            String between = lastEnd < 0 ? " " : text.substring(lastEnd, m.start());
            // 只有空格/连字符才算「连续」：逗号、冒号、括号都会切断专名序列
            boolean contiguous = between.isBlank();
            String token = m.group();
            boolean capitalized = isCapitalized(token);

            if (capitalized && (seq.isEmpty() || contiguous)) {
                seq.add(token);
            } else {
                flush(seq, anchors);
                if (capitalized) seq.add(token);
            }
            lastEnd = m.end();
            if (anchors.size() >= MAX_ANCHORS) break;
        }
        flush(seq, anchors);

        Matcher n = NUMBER.matcher(text);
        while (n.find() && anchors.size() < MAX_ANCHORS) {
            String num = n.group(1);
            if (!num.startsWith("19") && !num.startsWith("20")) anchors.add(num);
        }
        return anchors;
    }

    /** 两个标题的共享锚点（用于判定硬门是否命中） */
    public static Set<String> shared(Set<String> a, Set<String> b) {
        if (a == null || b == null || a.isEmpty() || b.isEmpty()) return Set.of();
        Set<String> out = new LinkedHashSet<>(a);
        out.retainAll(b);
        return out;
    }

    private static void flush(List<String> seq, Set<String> anchors) {
        if (seq.isEmpty()) return;
        List<String> words = normalizeWords(String.join(" ", seq));
        seq.clear();
        if (anchors.size() >= MAX_ANCHORS) return;
        String phrase = joinUseful(words);
        if (phrase != null) anchors.add(phrase);
    }

    /** 去标点、小写、去所有格；丢弃纯停用词 */
    private static List<String> normalizeWords(String raw) {
        List<String> words = new ArrayList<>();
        for (String w : raw.split("[^A-Za-z0-9'’.-]+")) {
            String lw = w.toLowerCase(Locale.ROOT)
                    .replace("’s", "").replace("'s", "")
                    .replaceAll("^[^a-z0-9]+", "")
                    .replaceAll("[^a-z0-9]+$", "");
            if (!lw.isEmpty()) words.add(lw);
        }
        return words;
    }

    /**
     * 把词序列拼成锚点。规则：
     * - 去掉首尾停用词（"After Trump" → "trump"）
     * - 单字长度 < 3 丢弃（"US"、"AI" 之类太泛）
     * - 整串是国家名派生词则丢弃
     * - 整串全部由停用词组成则丢弃
     */
    private static String joinUseful(List<String> words) {
        List<String> ws = new ArrayList<>(words);
        while (!ws.isEmpty() && STOP.contains(ws.get(0))) ws.remove(0);
        // 尾部只剥动词表：STOP 里的 "un" 会把 "Kim Jong Un" 削成 "kim jong"
        while (ws.size() > 1 && TRAILING.contains(ws.get(ws.size() - 1))) ws.remove(ws.size() - 1);
        if (ws.isEmpty()) return null;

        String phrase = String.join(" ", ws);
        if (phrase.length() < 3) return null;
        if (COUNTRY_DERIVED.contains(phrase)) return null;
        return phrase;
    }

    private static boolean isCapitalized(String token) {
        if (token.isEmpty()) return false;
        char c = token.charAt(0);
        if (!Character.isUpperCase(c)) return false;
        // 单字母大写（"A"、"I"）没有区分度
        return token.length() > 1;
    }
}
