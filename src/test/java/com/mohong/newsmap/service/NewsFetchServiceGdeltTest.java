package com.mohong.newsmap.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * GDELT 主聚合层单元测试：parsePubDate 的紧凑 UTC 格式分支 + parseGdeltArticles 响应解析。
 */
class NewsFetchServiceGdeltTest {

    // ============ parsePubDate：GDELT 紧凑 UTC 格式 ============

    @Test
    @DisplayName("GDELT 紧凑 UTC 格式（T 分隔）转东八区")
    void gdeltCompactDate() {
        LocalDateTime result = NewsFetchService.parsePubDate("20261105T071500Z");
        // UTC 07:15 = 东八区 15:15
        assertEquals(LocalDateTime.of(2026, 11, 5, 15, 15, 0), result);
    }

    @Test
    @DisplayName("GDELT 空格分隔变体也能解析")
    void gdeltSpaceSeparatedVariant() {
        LocalDateTime result = NewsFetchService.parsePubDate("20261105 071500Z");
        assertEquals(LocalDateTime.of(2026, 11, 5, 15, 15, 0), result);
    }

    // ============ parseGdeltArticles：响应解析与低质过滤 ============

    @Test
    @DisplayName("正常 articles 数组：字段映射完整，条目顺序保持")
    void parsesNormalArticles() throws Exception {
        String json = """
                {"articles": [
                  {"url": "https://example.com/a", "title": "Government announces new climate policy framework",
                   "seendate": "20261105T071500Z", "domain": "example.com",
                   "language": "English", "sourcecountry": "China"},
                  {"url": "https://example.com/b", "title": "Central bank raises interest rates amid inflation",
                   "seendate": "20261105T063000Z", "domain": "example.com",
                   "language": "English", "sourcecountry": "China"}
                ]}
                """;
        List<NewsFetchService.RssItem> items = NewsFetchService.parseGdeltArticles(json, "CHINA");
        assertEquals(2, items.size());
        assertEquals("Government announces new climate policy framework", items.get(0).title());
        assertEquals("https://example.com/a", items.get(0).link());
        assertEquals("20261105T071500Z", items.get(0).pubDate());
        assertEquals("", items.get(0).description());
    }

    @Test
    @DisplayName("短标题（<30 字符）作为低质转载垃圾被过滤")
    void filtersShortTitles() throws Exception {
        String json = """
                {"articles": [
                  {"url": "https://example.com/short", "title": "Best Used Cars in Delhi",
                   "seendate": "20261105T071500Z", "sourcecountry": "China"},
                  {"url": "https://example.com/ok", "title": "Parliament passes sweeping digital security legislation",
                   "seendate": "20261105T071500Z", "sourcecountry": "China"}
                ]}
                """;
        List<NewsFetchService.RssItem> items = NewsFetchService.parseGdeltArticles(json, "CHINA");
        assertEquals(1, items.size());
        assertEquals("Parliament passes sweeping digital security legislation", items.get(0).title());
    }

    @Test
    @DisplayName("空 articles 与缺失 articles 字段返回空列表（不是 null）")
    void emptyOrMissingArticlesYieldEmptyList() throws Exception {
        assertTrue(NewsFetchService.parseGdeltArticles("{\"articles\": []}", "CHINA").isEmpty());
        assertTrue(NewsFetchService.parseGdeltArticles("{}", "CHINA").isEmpty());
    }

    @Test
    @DisplayName("非法 JSON 抛异常（由调用方转 null 并告警）")
    void invalidJsonThrows() {
        try {
            NewsFetchService.parseGdeltArticles("not json", "CHINA");
            throw new AssertionError("应当抛出异常");
        } catch (Exception expected) {
            // 预期路径
        }
        assertNull(null); // 保持断言风格一致
    }
}
