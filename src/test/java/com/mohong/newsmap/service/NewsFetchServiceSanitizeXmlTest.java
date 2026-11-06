package com.mohong.newsmap.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 直连 RSS 的 XML 前处理测试。
 * 部分源（如 Anadolu）的 feed 前面带 BOM 或杂质，标准解析器会报「前言中不允许有内容」。
 */
class NewsFetchServiceSanitizeXmlTest {

    @Test
    @DisplayName("去掉 BOM 与文档前后的杂质，保留完整 XML")
    void stripsBomAndSurroundingJunk() {
        String raw = "\uFEFFgreeting junk\n<?xml version=\"1.0\"?><rss><channel/></rss>\n trailing";
        String cleaned = NewsFetchService.sanitizeXml(raw);

        assertTrue(cleaned.startsWith("<?xml"));
        assertTrue(cleaned.endsWith("</rss>"));
        assertFalse(cleaned.contains("junk"));
    }

    @Test
    @DisplayName("正常 XML 原样返回")
    void keepsCleanXmlUnchanged() {
        String xml = "<rss><channel/></rss>";
        assertEquals(xml, NewsFetchService.sanitizeXml(xml));
    }

    @Test
    @DisplayName("空输入与无标签输入不抛异常")
    void handlesDegenerateInput() {
        assertEquals("", NewsFetchService.sanitizeXml(null));
        assertEquals("", NewsFetchService.sanitizeXml(""));
        assertEquals("no tags here", NewsFetchService.sanitizeXml("no tags here"));
    }
}
