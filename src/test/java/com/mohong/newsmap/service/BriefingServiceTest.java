package com.mohong.newsmap.service;

import com.mohong.newsmap.dto.BriefingHighlightDTO;
import com.mohong.newsmap.dto.BriefingSectionDTO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 简报排序与多样性约束的单元测试（纯函数，不依赖数据库）。
 */
class BriefingServiceTest {

    private BriefingHighlightDTO item(long id, String tag, String severity,
                                      int todayReports, int totalReports) {
        BriefingHighlightDTO dto = new BriefingHighlightDTO();
        dto.setEventId(id);
        dto.setTag(tag);
        dto.setSeverity(severity);
        dto.setTodayReports(todayReports);
        dto.setTotalReports(totalReports);
        dto.setTitle("event-" + id);
        return dto;
    }

    @Test
    @DisplayName("严重度决定基础排序：单条危急 > 单条稳定")
    void criticalOutranksStable() {
        assertTrue(BriefingService.score(item(1, "POLITICS", "CRIT", 1, 1), false)
                > BriefingService.score(item(2, "GENERAL", "STBL", 1, 1), false));
    }

    @Test
    @DisplayName("严重度优先但可被持续性追平：单条危急仍排第一，长链稳定事件紧随其后")
    void severityLeadsButSustainedStoryCatchesUp() {
        double crit = BriefingService.score(item(1, "POLITICS", "CRIT", 1, 1), false);
        double sustained = BriefingService.score(item(2, "ECONOMY", "STBL", 5, 9), false);
        assertTrue(crit > sustained, "孤立的危急消息仍然优先");
        assertTrue(sustained > crit * 0.7, "持续发酵的事件不应被严重度完全压制");
    }

    @Test
    @DisplayName("当日报道数越多分数越高（同一严重度）")
    void moreReportsScoreHigher() {
        assertTrue(BriefingService.score(item(1, "TECH", "WARN", 3, 3), false)
                > BriefingService.score(item(2, "TECH", "WARN", 1, 3), false));
    }

    @Test
    @DisplayName("新事件加成：其余条件相同时 NEW 排在前面")
    void newEventGetsBoost() {
        BriefingHighlightDTO same = item(1, "HEALTH", "WARN", 1, 1);
        assertTrue(BriefingService.score(same, true) > BriefingService.score(same, false));
    }

    @Test
    @DisplayName("严重度为空时按 STBL 处理，不抛异常")
    void nullSeverityFallsBack() {
        BriefingHighlightDTO dto = item(1, "GENERAL", null, 1, 1);
        assertTrue(BriefingService.score(dto, false) > 0);
    }

    @Test
    @DisplayName("头条多样性：同主题最多 2 条，剩余名额再按分数补齐")
    void highlightsRespectTagDiversity() {
        List<BriefingHighlightDTO> sorted = new ArrayList<>();
        for (int i = 0; i < 8; i++) sorted.add(item(i, "TECH", "WARN", 2, 2));
        for (int i = 100; i < 102; i++) sorted.add(item(i, "POLITICS", "STBL", 1, 1));
        for (int i = 200; i < 202; i++) sorted.add(item(i, "ECONOMY", "STBL", 1, 1));

        List<BriefingHighlightDTO> picked = BriefingService.pickHighlights(sorted);
        assertEquals(8, picked.size());

        long tech = picked.stream().filter(x -> "TECH".equals(x.getTag())).count();
        long politics = picked.stream().filter(x -> "POLITICS".equals(x.getTag())).count();
        long economy = picked.stream().filter(x -> "ECONOMY".equals(x.getTag())).count();
        assertEquals(2, politics, "小众主题应全部占位，避免被单一大主题刷屏");
        assertEquals(2, economy, "小众主题应全部占位，避免被单一大主题刷屏");
        assertEquals(4, tech, "剩余名额再补给大主题");
    }

    @Test
    @DisplayName("头条数量上限为 8")
    void highlightsLimited() {
        List<BriefingHighlightDTO> sorted = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            sorted.add(item(i, "TAG" + (i % 5), "STBL", 1, 1));
        }
        assertEquals(8, BriefingService.pickHighlights(sorted).size());
    }

    @Test
    @DisplayName("主题分组剔除已进头条的事件，避免同一屏重复")
    void sectionsExcludeHighlightedEvents() {
        List<BriefingHighlightDTO> sorted = List.of(
                item(1, "TECH", "CRIT", 3, 3),
                item(2, "TECH", "WARN", 1, 1),
                item(3, "ECONOMY", "WARN", 2, 2));

        List<BriefingHighlightDTO> highlights = List.of(sorted.get(0));
        List<BriefingSectionDTO> sections = BriefingService.buildSections(sorted, highlights);

        List<Long> sectionIds = sections.stream()
                .flatMap(s -> s.getEvents().stream())
                .map(BriefingHighlightDTO::getEventId)
                .collect(Collectors.toList());
        assertFalse(sectionIds.contains(1L));
        assertTrue(sectionIds.contains(2L));
        assertTrue(sectionIds.contains(3L));
    }

    @Test
    @DisplayName("主题分组按当日报道数倒序，且每个主题最多 3 条")
    void sectionsSortedAndCapped() {
        List<BriefingHighlightDTO> sorted = new ArrayList<>();
        for (int i = 0; i < 6; i++) sorted.add(item(i, "GENERAL", "STBL", 1, 1));
        sorted.add(item(99, "DEFENSE", "CRIT", 7, 7));

        List<BriefingSectionDTO> sections = BriefingService.buildSections(sorted, List.of());
        assertEquals("DEFENSE", sections.get(0).getTag());
        assertTrue(sections.get(1).getEvents().size() <= 3);
    }

    // ============ 一句话摘要 + 排序理由 ============

    @Test
    @DisplayName("摘要：取最新 3 条标题拼接去重；单条报道不生成摘要")
    void summaryJoinsLatestTitles() {
        Map<Long, String> titles = Map.of(
                1L, "第一条报道标题",
                2L, "第二条报道标题",
                3L, "第三条报道标题",
                4L, "第一条报道标题"); // 与 1L 重复，应被去重

        String s = BriefingService.buildSummary(List.of(1L, 2L, 3L, 4L), titles, Map.of());
        assertTrue(s.contains("第三条报道标题"));
        assertEquals(1, s.split("第三条报道标题").length - 1, "重复标题应被去重");

        assertNull(BriefingService.buildSummary(List.of(1L), titles, Map.of()), "单条报道不需要摘要");
        assertNull(BriefingService.buildSummary(null, titles, Map.of()));
    }

    @Test
    @DisplayName("摘要：有真实摘要时优先用真实摘要，而不是拼标题")
    void summaryPrefersRealSummary() {
        Map<Long, String> titles = Map.of(1L, "标题一", 2L, "标题二");
        Map<Long, String> summaries = Map.of(2L, "沙特联军称一枚弹道导弹在麦地那上空被拦截。");

        String s = BriefingService.buildSummary(List.of(1L, 2L), titles, summaries);
        assertEquals("沙特联军称一枚弹道导弹在麦地那上空被拦截。", s);

        // 单条报道只要带真实摘要也应该生成摘要
        assertNotNull(BriefingService.buildSummary(List.of(2L), titles, summaries));
    }

    @Test
    @DisplayName("摘要：超长标题截断到 60 字符")
    void summaryTruncatesLongTitles() {
        String longTitle = "很长的标题".repeat(30); // 150 字符
        Map<Long, String> titles = Map.of(1L, longTitle, 2L, "第二条");

        String s = BriefingService.buildSummary(List.of(1L, 2L), titles, Map.of());
        assertNotNull(s);
        assertTrue(s.length() < longTitle.length());
        assertTrue(s.endsWith("…") || s.contains("…"));
    }

    @Test
    @DisplayName("排序理由：危急/当日多条/追踪天数/新事件，最多 3 条")
    void explainProducesReadableReasons() {
        BriefingHighlightDTO crit = item(1, "POLITICS", "CRIT", 3, 12);
        crit.setTrackedDays(5);
        List<String> reasons = BriefingService.explain(crit, false);
        assertTrue(reasons.contains("危急"));
        assertTrue(reasons.contains("当日 3 条报道"));
        assertTrue(reasons.contains("已追踪 5 天"));
        assertEquals(3, reasons.size(), "理由最多 3 条");

        BriefingHighlightDTO plain = item(2, "GENERAL", "STBL", 1, 1);
        plain.setTrackedDays(1);
        assertTrue(BriefingService.explain(plain, false).isEmpty(), "普通稳定事件无需解释");
        assertTrue(BriefingService.explain(item(3, "TECH", "WARN", 1, 1), true).contains("新事件"));
    }
}
