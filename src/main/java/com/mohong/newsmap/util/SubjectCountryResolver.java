package com.mohong.newsmap.util;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 主体国推导：判断一条新闻/事件「讲的是哪个国家的事」。
 *
 * <p>为什么必须单独做：现有 {@code news_item.country_id} 是两种口径混写的——
 * GDELT 通道直接沿用查询参数 {@code sourcecountry:<FIPS>}，记的是**发稿媒体所在国**；
 * 媒体源通道用 {@link CountryInference} 匹配标题，记的才是**事件主体国**。
 * 跨事件对齐若直接按 country_id 划分「不同国家视角」，会把「BBC 报道的美国新闻记成英国」
 * 这类偏差放大成误配（详见 docs/design-cross-event-two-layer.md 第 3.1 节）。
 *
 * <p>推导顺序（三票，越靠前越可信）：
 * <ol>
 *   <li>机构/专名 → 国家（美联储、克里姆林宫、唐宁街）——比国名更精确地指向主体</li>
 *   <li>{@link CountryInference} 文本别名（白宫、莫斯科、东京）</li>
 *   <li>事件/新闻已有的 country 字段兜底（可能是来源国，标记为低置信）</li>
 * </ol>
 * 前两票指向同一国时标记为 {@code ANCHOR_CONFIRMED}，这是 P1 审查页里最该优先看的样本。
 */
public final class SubjectCountryResolver {

    private SubjectCountryResolver() {}

    /** 推导依据：决定这条建议的可信度，审查页按它排序 */
    public static final String BASIS_CONFIRMED = "ANCHOR_CONFIRMED";
    public static final String BASIS_INSTITUTION = "INSTITUTION";
    public static final String BASIS_TEXT = "TEXT_ALIAS";
    public static final String BASIS_EVENT = "EVENT_FALLBACK";

    /*
     * 关于 ANCHOR_CONFIRMED 的准确含义：它表示「机构表与文本别名表指向同一个国家」，
     * 不是两个统计独立的信号投票——两张表刻意共享了一部分专名（white house、bank of japan…），
     * 这样才能避免机构票被地名票淹没。两张表都命中时一致，仍比单表命中更可信，
     * 但不要把它理解成「两次独立验证」。
     */

    /** 主体国推导结果：国家码 + 依据 */
    public record Result(String code, String basis) {
        public boolean highConfidence() {
            return BASIS_CONFIRMED.equals(basis) || BASIS_INSTITUTION.equals(basis);
        }
    }

    /**
     * 机构 / 政府机关 / 央行 / 交易所 → 国家码（多词短语，大小写不敏感）。
     *
     * <p>只收「几乎只可能属于该国」的专名。刻意排除了 ECB、欧盟委员会、联合国这类跨国机构
     * （它们没有对应国家，硬塞会给候选集制造噪声）。
     */
    private static final Map<String, Pattern> INSTITUTIONS = buildInstitutions();

    /**
     * 缩写单独一张表，且**大小写敏感**：'Fed up with gridlock' 里的 fed 是形容词，
     * 不能当成美联储。全局 CASE_INSENSITIVE 会连缩写一起放宽，必须分开编译。
     */
    private static final Map<String, Pattern> ACRONYMS = buildAcronyms();

    private static Map<String, Pattern> buildInstitutions() {
        Map<String, String> raw = new LinkedHashMap<>();
        raw.put("USA", "federal reserve|wall street|silicon valley|capitol hill|white house|pentagon"
                + "|state department|treasury department|supreme court|homeland security|dow jones|nasdaq");
        raw.put("RUSSIA", "kremlin|state duma|roscosmos");
        raw.put("UK", "downing street|westminster|bank of england|house of commons|no\\.? 10\\b");
        raw.put("CHINA", "people's bank of china|state council|politburo|national people's congress");
        raw.put("JAPAN", "bank of japan|japanese diet");
        raw.put("GERMANY", "bundestag|bundesbank|bundesrat");
        raw.put("FRANCE", "elysee|matignon|banque de france");
        raw.put("INDIA", "reserve bank of india|lok sabha|rajya sabha");
        raw.put("SOUTHKOREA", "bank of korea|national assembly of korea");
        raw.put("BRAZIL", "banco central do brasil|supreme federal court");
        raw.put("CANADA", "bank of canada|parliament hill");
        raw.put("AUSTRALIA", "reserve bank of australia");
        raw.put("TURKEY", "central bank of turkey");
        raw.put("SAUDI", "aramco|saudi central bank");
        raw.put("ITALY", "banca d'italia|palazzo chigi");
        raw.put("SPAIN", "banco de espana|la moncloa");
        raw.put("MEXICO", "banxico|national palace");
        raw.put("EGYPT", "central bank of egypt");
        raw.put("ARGENTINA", "banco central de la republica argentina|casa rosada");
        raw.put("INDONESIA", "bank indonesia");
        raw.put("SOUTHAFRICA", "south african reserve bank|union buildings");

        Map<String, Pattern> out = new LinkedHashMap<>();
        raw.forEach((code, regex) -> out.put(code, Pattern.compile(regex, Pattern.CASE_INSENSITIVE)));
        return Map.copyOf(out);
    }

    private static Map<String, Pattern> buildAcronyms() {
        Map<String, String> raw = new LinkedHashMap<>();
        // 只认全大写或首字母大写的形态：FED 全大写也算（新闻标题常见），fed 小写不算
        raw.put("USA", "\\bFed\\b|\\bFED\\b|\\bFBI\\b|\\bCIA\\b|\\bNASA\\b|\\bFDA\\b|\\bSEC\\b|\\bUSDA\\b");
        raw.put("RUSSIA", "\\bFSB\\b");
        raw.put("UK", "\\bMI5\\b|\\bMI6\\b");
        raw.put("CHINA", "\\bPBOC\\b|\\bPLA\\b");
        raw.put("JAPAN", "\\bBOJ\\b");
        raw.put("INDIA", "\\bRBI\\b");
        raw.put("AUSTRALIA", "\\bRBA\\b");
        raw.put("TURKEY", "\\bAKP\\b");

        Map<String, Pattern> out = new LinkedHashMap<>();
        raw.forEach((code, regex) -> out.put(code, Pattern.compile(regex)));
        return Map.copyOf(out);
    }

    /**
     * 推导主体国。
     *
     * @param title       事件标题（优先用最新标题）
     * @param eventCountry 现有事件/新闻的 country 码，作为最后一票兜底（可为 null）
     */
    public static Result resolve(String title, String eventCountry) {
        String institution = matchInstitution(title);
        String textAlias = title == null || title.isBlank()
                ? null
                : CountryInference.infer(title, null).orElse(null);

        if (institution != null && institution.equals(textAlias)) {
            return new Result(institution, BASIS_CONFIRMED);
        }
        if (institution != null) {
            return new Result(institution, BASIS_INSTITUTION);
        }
        if (textAlias != null) {
            return new Result(textAlias, BASIS_TEXT);
        }
        return new Result(eventCountry, BASIS_EVENT);
    }

    /** 命中机构表则返回国家码；多个国家同时命中时取「最先出现在标题里」的那个（通常是主语） */
    private static String matchInstitution(String title) {
        if (title == null || title.isBlank()) return null;
        String code = null;
        int pos = Integer.MAX_VALUE;
        for (Map<String, Pattern> table : java.util.List.of(INSTITUTIONS, ACRONYMS)) {
            for (Map.Entry<String, Pattern> e : table.entrySet()) {
                Matcher m = e.getValue().matcher(title);
                if (m.find() && m.start() < pos) {
                    pos = m.start();
                    code = e.getKey();
                }
            }
        }
        return code;
    }

    /** 审查页展示用：依据的中文说明 */
    public static String describe(String basis) {
        return switch (basis == null ? "" : basis) {
            case BASIS_CONFIRMED -> "机构+文本一致";
            case BASIS_INSTITUTION -> "机构专名";
            case BASIS_TEXT -> "标题国名";
            case BASIS_EVENT -> "沿用原归属";
            default -> "未知";
        };
    }

    /** 仅用于单测与调试 */
    static Optional<String> institutionOf(String title) {
        return Optional.ofNullable(matchInstitution(title));
    }
}
