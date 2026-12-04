package com.mohong.newsmap.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 主体国推导的依据分三档，审查页按档位判断建议可信度：
 * 机构专名 > 标题国名 > 沿用原归属（可能是来源国，最不可信）。
 */
class SubjectCountryResolverTest {

    @Test
    @DisplayName("机构专名命中：美联储 → 美国，即使事件原归属是别的国家")
    void institutionWinsOverEventCountry() {
        SubjectCountryResolver.Result r = SubjectCountryResolver.resolve(
                "Fed holds rates steady amid tariff pressure", "UK");
        // 机构表（ACRONYMS）与文本别名表都收了 Fed，两票一致 → 落到最高档；
        // 关键断言是 country 为 USA 而不是事件归属的 UK
        assertEquals("USA", r.code());
        assertEquals(SubjectCountryResolver.BASIS_CONFIRMED, r.basis());
        assertTrue(r.highConfidence());
    }

    @Test
    @DisplayName("机构与文本指向同一国时标记为最高置信档")
    void institutionAndTextAgreeIsConfirmed() {
        SubjectCountryResolver.Result r = SubjectCountryResolver.resolve(
                "White House defends Fed independence", "USA");
        assertEquals("USA", r.code());
        assertEquals(SubjectCountryResolver.BASIS_CONFIRMED, r.basis());
    }

    @Test
    @DisplayName("只有标题国名时按文本档")
    void textAliasOnly() {
        SubjectCountryResolver.Result r = SubjectCountryResolver.resolve(
                "Protests continue across Paris suburbs", "USA");
        assertEquals("FRANCE", r.code());
        assertEquals(SubjectCountryResolver.BASIS_TEXT, r.basis());
    }

    @Test
    @DisplayName("机构专名比标题里的地名更接近主体（美联储谈伦敦通胀，主体仍是美国）")
    void institutionBeatsIncidentalLocation() {
        // 地名放在前面，让文本票明确指向 UK，才能真正验到「机构票压过地名票」
        SubjectCountryResolver.Result r = SubjectCountryResolver.resolve(
                "London investors brace as Fed warns on inflation", "UK");
        assertEquals("USA", r.code());
        assertEquals(SubjectCountryResolver.BASIS_INSTITUTION, r.basis());
    }

    @Test
    @DisplayName("两票都无信号时沿用原归属，并明确标记为低置信")
    void fallsBackToEventCountry() {
        SubjectCountryResolver.Result r = SubjectCountryResolver.resolve(
                "Markets rally on strong earnings", "USA");
        assertEquals("USA", r.code());
        assertEquals(SubjectCountryResolver.BASIS_EVENT, r.basis());
        assertTrue(!r.highConfidence());
    }

    @Test
    @DisplayName("机构缩写的精确大小写：'fed up' 不应命中美联储")
    void fedAcronymIsCaseSensitive() {
        SubjectCountryResolver.Result r = SubjectCountryResolver.resolve(
                "Voters are fed up with gridlock", "USA");
        assertEquals(SubjectCountryResolver.BASIS_EVENT, r.basis());
    }

    @Test
    @DisplayName("依据的中文说明覆盖全部档位")
    void describeAllBases() {
        assertEquals("机构+文本一致", SubjectCountryResolver.describe(SubjectCountryResolver.BASIS_CONFIRMED));
        assertEquals("机构专名", SubjectCountryResolver.describe(SubjectCountryResolver.BASIS_INSTITUTION));
        assertEquals("标题国名", SubjectCountryResolver.describe(SubjectCountryResolver.BASIS_TEXT));
        assertEquals("沿用原归属", SubjectCountryResolver.describe(SubjectCountryResolver.BASIS_EVENT));
    }
}
