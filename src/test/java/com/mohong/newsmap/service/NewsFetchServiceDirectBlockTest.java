package com.mohong.newsmap.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 直连熔断退避：长期不可达的 host（如 news.google.com）不应每轮都重新探测，
 * 否则每轮白等一次 20 秒连接超时。
 */
class NewsFetchServiceDirectBlockTest {

    @Test
    @DisplayName("首次熔断 30 分钟")
    void firstBlockIsThirtyMinutes() {
        assertEquals(30 * 60_000L, NewsFetchService.directBlockSpan(1));
    }

    @Test
    @DisplayName("连续熔断递增到 2 小时")
    void secondBlockIsTwoHours() {
        assertEquals(2 * 60 * 60_000L, NewsFetchService.directBlockSpan(2));
    }

    @Test
    @DisplayName("第三次起封顶 6 小时")
    void laterBlocksCapAtSixHours() {
        assertEquals(6 * 60 * 60_000L, NewsFetchService.directBlockSpan(3));
        assertEquals(6 * 60 * 60_000L, NewsFetchService.directBlockSpan(99));
    }
}
