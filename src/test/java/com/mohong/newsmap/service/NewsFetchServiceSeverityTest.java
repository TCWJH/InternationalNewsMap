package com.mohong.newsmap.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 严重度判定（词边界正则）与 HTML 实体反转义的单元测试。
 *
 * 背景：旧实现用 contains 匹配严重度，award/aware/software 里的 "war"、
 * skill 里的 "kill"、体育 striker 里的 "strike" 全部误判为危急，
 * 实测当天 48 条危急约 10 条是这类误报。
 */
class NewsFetchServiceSeverityTest {

    // ==================== 误报回归（修复前均为 CRIT） ====================

    @Test
    @DisplayName("award/aware/software 不再命中 war（词边界）")
    void awardAwareSoftwareNotCritical() {
        assertEquals("STBL", NewsItemProcessor.detectSeverity("Film festival announces award winners"));
        assertEquals("STBL", NewsItemProcessor.detectSeverity("Users should be aware of phishing scams"));
        assertEquals("STBL", NewsItemProcessor.detectSeverity("Software update improves battery life"));
        assertEquals("STBL", NewsItemProcessor.detectSeverity("Software engineer wins award for awareness campaign"));
    }

    @Test
    @DisplayName("skill 不再命中 kill")
    void skillNotCritical() {
        assertEquals("STBL", NewsItemProcessor.detectSeverity("Highly skilled workers in demand"));
    }

    @Test
    @DisplayName("体育 striker 不再命中 strike")
    void strikerNotCritical() {
        assertEquals("STBL", NewsItemProcessor.detectSeverity("Barcelona sign 18-year-old World Cup striker Hamza"));
    }

    // ==================== 正报不回归（修复前能命中的仍要命中） ====================

    @Test
    @DisplayName("真实战事标题仍判危急")
    void realConflictStillCritical() {
        assertEquals("CRIT", NewsItemProcessor.detectSeverity("U.S.-Iran war enters third day as attacks continue"));
        assertEquals("CRIT", NewsItemProcessor.detectSeverity("Russian missile strike hits Kyiv power grid"));
        assertEquals("CRIT", NewsItemProcessor.detectSeverity("Explosion reported near embassy, 3 killed"));
        assertEquals("CRIT", NewsItemProcessor.detectSeverity("Nuclear talks collapse amid invasion fears"));
        assertEquals("CRIT", NewsItemProcessor.detectSeverity("边境发生武装袭击事件"));
        assertEquals("CRIT", NewsItemProcessor.detectSeverity("俄军导弹打击基辅基础设施"));
    }

    @Test
    @DisplayName("警告级词命中 WARN，且不影响危急优先")
    void warningLevel() {
        assertEquals("WARN", NewsItemProcessor.detectSeverity("Trade tensions rise as sanctions loom"));
        assertEquals("WARN", NewsItemProcessor.detectSeverity("Protesters gather amid election dispute"));
        assertEquals("WARN", NewsItemProcessor.detectSeverity("双方关系持续紧张"));
        // 同时出现危急与警告词时危急优先
        assertEquals("CRIT", NewsItemProcessor.detectSeverity("Protest turns deadly as war escalates"));
    }

    @Test
    @DisplayName("无命中与空输入按稳定处理")
    void stableFallback() {
        assertEquals("STBL", NewsItemProcessor.detectSeverity("Central bank releases quarterly report"));
        assertEquals("STBL", NewsItemProcessor.detectSeverity(""));
        assertEquals("STBL", NewsItemProcessor.detectSeverity(null));
    }

    // ==================== HTML 实体反转义 ====================

    @Test
    @DisplayName("常见命名实体反转义")
    void namedEntities() {
        assertEquals("China & Taiwan Update", RssTextUtil.unescapeHtml("China &amp; Taiwan Update"));
        assertEquals("He said \"hello\"", RssTextUtil.unescapeHtml("He said &quot;hello&quot;"));
        assertEquals("It's fine", RssTextUtil.unescapeHtml("It&#39;s fine"));
        assertEquals("a < b > c", RssTextUtil.unescapeHtml("a &lt; b &gt; c"));
        assertEquals("\u201C引号\u201D", RssTextUtil.unescapeHtml("&ldquo;引号&rdquo;"));
    }

    @Test
    @DisplayName("数字与十六进制实体反转义")
    void numericEntities() {
        assertEquals("'", RssTextUtil.unescapeHtml("&#x27;"));
        assertEquals("\u4e2d", RssTextUtil.unescapeHtml("&#20013;"));
    }

    @Test
    @DisplayName("非法或超范围实体保持原文，不抛异常")
    void invalidEntitiesPreserved() {
        assertEquals("&#999999999999;", RssTextUtil.unescapeHtml("&#999999999999;"));
        assertEquals("&unknown;", RssTextUtil.unescapeHtml("&unknown;"));
    }

    @Test
    @DisplayName("无实体与空值原样返回")
    void passthrough() {
        assertEquals("plain title", RssTextUtil.unescapeHtml("plain title"));
        assertEquals("", RssTextUtil.unescapeHtml(""));
        assertEquals(null, RssTextUtil.unescapeHtml(null));
    }
}
