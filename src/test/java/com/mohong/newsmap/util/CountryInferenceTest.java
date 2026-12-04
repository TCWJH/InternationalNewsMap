package com.mohong.newsmap.util;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 国家推断测试：媒体源是全球新闻，归属国只能从文本判断，
 * 判错会直接污染某个国家的事件树与地图统计，所以规则要锁住。
 */
class CountryInferenceTest {

    @Test
    void titleWinsEvenIfSummaryMentionsAnotherCountryMore() {
        // 实测踩过的坑：摘要里 Spain 出现多次，但新闻主角是美国大选
        Optional<String> code = CountryInference.infer(
                "How other countries are reacting to the U.S. election results",
                "Iran says the U.S. election results reflect a rejection of war. Spain's prime minister "
                        + "welcomed the outcome. Spain and other European allies are watching closely.");
        assertEquals(Optional.of("USA"), code);
    }

    @Test
    void summaryIsUsedOnlyWhenTitleHasNoCountry() {
        Optional<String> code = CountryInference.infer(
                "Central bank raises rates to 12-year high",
                "The Bank of Japan lifted its policy rate, the first hike in Tokyo since 2007.");
        assertEquals(Optional.of("JAPAN"), code);
    }

    @Test
    void pronounUsIsNotMistakenForUnitedStates() {
        Optional<String> code = CountryInference.infer(
                "Coach tells us the team is ready",
                "He told us the squad had trained hard all week.");
        assertTrue(code.isEmpty(), "代词 us 不应被当成美国，实际=" + code);
    }

    @Test
    void returnsEmptyWhenNoKnownCountryIsMentioned() {
        // 伊朗/以色列不在库里，不应硬塞给某个国家
        Optional<String> code = CountryInference.infer(
                "Iran and Israel exchange fire overnight",
                "The strikes hit targets near Tehran and Tel Aviv.");
        assertTrue(code.isEmpty(), "库里没有的国家不应被推断出来，实际=" + code);
    }

    @Test
    void demonymsAndCapitalsMapToTheirCountry() {
        assertEquals(Optional.of("SOUTHKOREA"), CountryInference.infer("Korean students protest in Seoul", null));
        assertEquals(Optional.of("SOUTHAFRICA"), CountryInference.infer("Johannesburg power cuts worsen", null));
        assertEquals(Optional.of("TURKEY"), CountryInference.infer("Turkish lira slides further", null));
    }

    @Test
    void bareAfricaIsNotSouthAfrica() {
        Optional<String> code = CountryInference.infer("Aid reaches drought-hit Africa", null);
        assertTrue(code.isEmpty(), "「非洲」不等于「南非」，实际=" + code);
    }

    // ============ 机构别名（财经/科技新闻常常通篇不出现国名） ============

    @Test
    void institutionsMapToTheirCountry() {
        assertEquals(Optional.of("USA"), CountryInference.infer("Fed holds rates steady as inflation cools", null));
        assertEquals(Optional.of("USA"), CountryInference.infer("Wall Street rallies on tech earnings", null));
        assertEquals(Optional.of("UK"), CountryInference.infer("Downing Street denies reshuffle rumours", null));
        assertEquals(Optional.of("GERMANY"), CountryInference.infer("Bundesbank warns on wage growth", null));
        assertEquals(Optional.of("JAPAN"), CountryInference.infer("Nikkei closes at record high", null));
        assertEquals(Optional.of("CHINA"), CountryInference.infer("PBoC cuts reserve requirement ratio", null));
        assertEquals(Optional.of("SAUDI"), CountryInference.infer("Aramco lifts dividend despite price slump", null));
    }

    @Test
    void fedUpIsNotTheFederalReserve() {
        // 别名写成大小写敏感的 "!Fed" + 负向断言排除 "Fed up"：
        // 忽略大小写会命中 "he fed the dog"，纯大小写敏感又会命中句首的 "Fed up"
        Optional<String> code = CountryInference.infer("Fed up with delays, commuters demand refunds", null);
        assertTrue(code.isEmpty(), "「fed up」不应被当成美联储，实际=" + code);
    }

    @Test
    void leadersMapToTheirCountry() {
        // 与 putin / modi / macron / erdogan 保持一致：美国也收领导人名
        // 实测漏判：媒体源里 "Trump touts imminent decision on Iran" 曾落进全球流
        assertEquals(Optional.of("USA"), CountryInference.infer(
                "Trump touts imminent decision on potential new attack on Iran", null));
        // 小写 trump 是动词/牌类，不能命中
        assertTrue(CountryInference.infer("Voters trump rivals in local primaries", null).isEmpty());
    }

    @Test
    void crossBorderOrganisationsAreNotMappedToAnyCountry() {
        // EU / NATO / OPEC 是跨国组织，映射到任何单一国家都会把跨国议题判错国
        assertTrue(CountryInference.infer("EU and NATO weigh new defence pact", null).isEmpty());
        assertTrue(CountryInference.infer("OPEC+ agrees to extend output cuts", null).isEmpty());
    }

    // ============ "国家名: " 标题前缀（AllAfrica 风格） ============

    @Test
    void titlePrefixWinsEvenWhenBodyMentionsAnotherCountry() {
        // 前缀是最强信号：正文再提别国也不能改判
        assertEquals(Optional.of("EGYPT"), CountryInference.infer(
                "Egypt: High court ruling reshapes media law", "Cairo judges met French envoys."));
        assertEquals(Optional.of("BRAZIL"), CountryInference.infer("Brazil: Amazon fund expanded", null));
        assertEquals(Optional.of("SOUTHAFRICA"), CountryInference.infer("South Africa: Grid repairs begin", null));
        assertEquals(Optional.of("SAUDI"), CountryInference.infer("Saudi Arabia: Vision projects reviewed", null));
    }

    @Test
    void nonCountryPrefixesFallThroughToBody() {
        // "Africa:" 不是国家，应继续走正文推断（正文里也只提 Africa → 空都不给）
        assertTrue(CountryInference.infer("Africa: Why Keeping Africa's Workers Cool Is An Economic Issue", null).isEmpty());
        // 前缀认不出但正文可推断
        assertEquals(Optional.of("USA"), CountryInference.infer("Analysis: What the White House budget means", null));
        // 无空格的冒号（如 "U.S.:" 被前缀正则排除后仍靠别名命中）
        assertEquals(Optional.of("USA"), CountryInference.infer("U.S.: Markets rally on rate hopes", null));
    }
}
