package com.mohong.newsmap.util;

import java.util.Map;

/**
 * 国家代码 → 大洲代码 推断工具。
 *
 * 替代原 Continent 实体的"国家归属大洲"外键关系：
 * 通过静态映射表，在运行时由国家代码直接推断大洲。
 *
 * 对应前端 src/data/continents.ts 中的大洲定义。
 */
public final class ContinentInference {

    private ContinentInference() {}

    /**
     * 国家代码（CHINA/USA 等）→ 大洲代码（asia/europe 等）
     * 仅覆盖系统实际使用的 21 个国家。
     */
    private static final Map<String, String> COUNTRY_TO_CONTINENT = Map.ofEntries(
            // 亚洲
            Map.entry("CHINA", "asia"),
            Map.entry("JAPAN", "asia"),
            Map.entry("INDIA", "asia"),
            Map.entry("SOUTHKOREA", "asia"),
            Map.entry("INDONESIA", "asia"),
            Map.entry("SAUDI", "asia"),
            // 欧洲
            Map.entry("RUSSIA", "europe"),
            Map.entry("GERMANY", "europe"),
            Map.entry("FRANCE", "europe"),
            Map.entry("UK", "europe"),
            Map.entry("ITALY", "europe"),
            Map.entry("SPAIN", "europe"),
            Map.entry("TURKEY", "europe"),
            // 北美洲
            Map.entry("USA", "northamerica"),
            Map.entry("CANADA", "northamerica"),
            Map.entry("MEXICO", "northamerica"),
            // 南美洲
            Map.entry("BRAZIL", "southamerica"),
            Map.entry("ARGENTINA", "southamerica"),
            // 非洲
            Map.entry("EGYPT", "africa"),
            Map.entry("SOUTHAFRICA", "africa"),
            // 大洋洲
            Map.entry("AUSTRALIA", "oceania")
    );

    /**
     * 由国家代码推断大洲代码（统一大写）。
     * @param countryCode 系统国家代码（如 "CHINA"）
     * @return 大洲代码（如 "ASIA"），未知国家返回 "UNKNOWN"
     */
    public static String continentOf(String countryCode) {
        if (countryCode == null) return "UNKNOWN";
        String continent = COUNTRY_TO_CONTINENT.get(countryCode.toUpperCase());
        return continent != null ? continent.toUpperCase() : "UNKNOWN";
    }
}
