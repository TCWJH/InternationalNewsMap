package com.mohong.newsmap.service;

import com.mohong.newsmap.entity.Country;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 事件词元的提取、归一与加权（纯函数，无状态，便于单元测试）。
 *
 * 权重设计：标题词 2.0、摘要中的专名/数字 1.5、引号内专名 2.5、中文二元组 1.0。
 * 摘要只取**专有名词与数字**这类高区分度词元，不取普通词汇——
 * 否则摘要里的套话会把所有同题材新闻拉到一起。
 *
 * 精度控制（实测误并的主要来源都在这里）：
 *  - 国家名与派生词（Russian/Japanese/australia's…）全部剔除，
 *    否则「澳大利亚的天气」会因为共享 australian 并进「澳大利亚的世界杯」；
 *  - 通用新闻词（live/update/breaking/strategy/unveil…）进停用表，避免靠套话桥接；
 *  - 中文无分词器时用二元组近似，噪声偏大所以权重最低。
 *
 * 本类由 EventClusterService 拆分而来，词元算法与拆分前逐行一致。
 */
final class EventTerms {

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

    private EventTerms() {
    }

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

    /** 事件关键词串（逗号分隔）反解为词元表，权重按前缀推断 */
    static Map<String, Double> parseEventTokens(String keywords) {
        if (keywords == null || keywords.isBlank()) return Collections.emptyMap();
        Map<String, Double> tokens = new LinkedHashMap<>();
        for (String token : keywords.split(",")) {
            if (token.isEmpty()) continue;
            mergeWeight(tokens, token, weightOf(token));
        }
        return tokens;
    }
}
