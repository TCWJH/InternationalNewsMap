package com.mohong.newsmap.service;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 采集通道的静态 feed 配置：21 个覆盖国的检索参数、媒体源清单、
 * GDELT sourcecountry 值 → 系统国家代码映射。
 */
final class FetchFeedConfig {

    private FetchFeedConfig() {}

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
    static final Map<String, String[]> RSS_COUNTRY_MAP = new LinkedHashMap<>();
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
    static final String[][] GLOBAL_FEEDS = {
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
}
