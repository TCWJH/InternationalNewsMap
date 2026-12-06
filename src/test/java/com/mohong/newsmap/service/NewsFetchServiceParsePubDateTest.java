package com.mohong.newsmap.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * NewsItemProcessor.parsePubDate 单元测试。
 * 覆盖 Google RSS 原生 RFC 822、rss2json UTC 文本、ISO 回退与异常输入。
 */
class NewsFetchServiceParsePubDateTest {

    @Test
    @DisplayName("直连 Google RSS 的 RFC 822 格式（GMT）转东八区")
    void rfc822FromGoogleRss() {
        LocalDateTime result = NewsItemProcessor.parsePubDate("Wed, 04 Nov 2026 00:30:00 GMT");
        // GMT 00:30 = 东八区 08:30
        assertEquals(LocalDateTime.of(2026, 11, 4, 8, 30, 0), result);
    }

    @Test
    @DisplayName("rss2json 的 UTC 文本格式转东八区")
    void utcTextFromRss2Json() {
        LocalDateTime result = NewsItemProcessor.parsePubDate("2026-11-04 02:15:00");
        // UTC 02:15 = 东八区 10:15
        assertEquals(LocalDateTime.of(2026, 11, 4, 10, 15, 0), result);
    }

    @Test
    @DisplayName("ISO 格式回退（自带时区）")
    void isoFallback() {
        LocalDateTime result = NewsItemProcessor.parsePubDate("2026-11-04T03:00:00+01:00");
        // +01:00 03:00 = 东八区 10:00
        assertEquals(LocalDateTime.of(2026, 11, 4, 10, 0, 0), result);
    }

    @Test
    @DisplayName("无法解析或空输入返回 null")
    void invalidInputReturnsNull() {
        assertNull(NewsItemProcessor.parsePubDate("not-a-date"));
        assertNull(NewsItemProcessor.parsePubDate(""));
        assertNull(NewsItemProcessor.parsePubDate(null));
    }
}
