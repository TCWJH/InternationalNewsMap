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
}
