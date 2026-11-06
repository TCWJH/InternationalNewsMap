package com.mohong.newsmap.service;

import com.mohong.newsmap.entity.Country;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 事件聚类核心算法测试：词元提取、权重、国家派生词剔除、相似度判定。
 * 这些决定了归并质量，且是纯函数，最适合做回归测试。
 */
class EventClusterServiceTest {

    private Country country(String code, String nameCn, String nameEn) {
        Country c = new Country();
        c.setCode(code);
        c.setNameCn(nameCn);
        c.setNameEn(nameEn);
        return c;
    }

    private Map<String, Double> tokens(String title) {
        return EventClusterService.extractTokens(title, null, null);
    }

    @Test
    void englishTitleKeepsContentWordsAndDropsStopwords() {
        Map<String, Double> tokens = EventClusterService.extractTokens(
                "Japan unveils new semiconductor research hub to boost chip self-sufficiency", null, null);

        assertTrue(tokens.containsKey("semiconductor"));
        assertTrue(tokens.containsKey("research"));
        // 栏目词/通用动作词被过滤，否则会靠套话把不同事件连起来
        assertFalse(tokens.containsKey("unveil"));
        assertFalse(tokens.containsKey("new"));
        // 实词保留
        assertTrue(tokens.containsKey("boost"));
    }

    @Test
    void chineseTitleIsSplitIntoBigrams() {
        Map<String, Double> tokens = EventClusterService.extractTokens("跨境能源管道谈判达成初步协议", null, null);

        assertTrue(tokens.containsKey("能源"));
        assertTrue(tokens.containsKey("管道"));
        assertTrue(tokens.containsKey("谈判"));
        assertTrue(tokens.containsKey("协议"));
    }

    @Test
    void countryNameAndDemonymsAreRemovedToAvoidFalseSimilarity() {
        Country australia = country("AUSTRALIA", "澳大利亚", "Australia");

        Map<String, Double> tokens = EventClusterService.extractTokens(
                "Australian PM defends Australia's climate stance", null, australia);

        assertFalse(tokens.containsKey("australia"));
        assertFalse(tokens.containsKey("australian"));
        assertFalse(tokens.containsKey("australia's"));
        assertTrue(tokens.containsKey("climate"));
        assertTrue(tokens.containsKey("stance"));
    }

    @Test
    void possessiveAndPluralFormsAreNormalized() {
        assertEquals("australia", EventClusterService.normalize("australia's"));
        assertEquals("missile", EventClusterService.normalize("missiles"));
        assertEquals("sanction", EventClusterService.normalize("sanctions"));
        // 以 ss 结尾的单词不误删
        assertEquals("press", EventClusterService.normalize("press"));

        Map<String, Double> a = tokens("Houthi missiles fired at Saudi city intercepted");
        Map<String, Double> b = tokens("Houthi missile intercepted over Saudi city");
        assertTrue(EventClusterService.similarity(a, b) >= EventClusterService.SIMILARITY_THRESHOLD);
    }

    @Test
    void similarTitlesScoreAboveThreshold() {
        Map<String, Double> a = tokens("Iran nuclear talks resume in Vienna after delay");
        Map<String, Double> b = tokens("Iran nuclear talks resume in Vienna with new proposal");

        double score = EventClusterService.similarity(a, b);
        assertTrue(score >= EventClusterService.SIMILARITY_THRESHOLD,
                "同一事件的后续报道应命中阈值，实际=" + score);
    }

    @Test
    void unrelatedTitlesScoreBelowThreshold() {
        Map<String, Double> a = tokens("Argentina inflation slows as reforms take effect");
        Map<String, Double> b = tokens("Argentina wins cricket series against Australia");

        double score = EventClusterService.similarity(a, b);
        assertTrue(score < EventClusterService.SIMILARITY_THRESHOLD,
                "无关新闻不应归入同一事件，实际=" + score);
    }

    @Test
    void singleSharedTokenIsRejected() {
        Map<String, Double> a = Map.of("nuclear", 2.0, "talks", 2.0, "vienna", 2.0, "delay", 2.0, "proposal", 2.0);
        Map<String, Double> b = Map.of("nuclear", 2.0, "cricket", 2.0, "series", 2.0, "india", 2.0, "match", 2.0);

        // 只共享 1 个词元 → 视为无关，避免偶然命中把两条新闻串起来
        assertEquals(0.0, EventClusterService.similarity(a, b));
    }

    @Test
    void summaryContributesOnlyProperNounsAndNumbers() {
        String title = "Missile intercepted over Saudi city, coalition says";
        String summary = "A ballistic missile fired at the Saudi city of Medina was intercepted Thursday, "
                + "a spokesman for the coalition fighting Yemen's Houthi rebels said. "
                + "The attack came as 12 people were wounded.";

        Map<String, Double> withSummary = EventClusterService.extractTokens(title, summary, null);
        Map<String, Double> titleOnly = EventClusterService.extractTokens(title, null, null);

        // 摘要里的专名参与：Medina / Houthi
        assertTrue(withSummary.containsKey("medina"));
        assertTrue(withSummary.containsKey("houthi"));
        // 摘要里的普通词汇不参与
        assertFalse(withSummary.containsKey("spokesman"));
        assertFalse(withSummary.containsKey("ballistic"));
        // 数字参与
        assertTrue(withSummary.containsKey("n:12"));
        assertTrue(withSummary.size() > titleOnly.size());
    }

    @Test
    void eventKeywordsRoundTripWithInferredWeights() {
        String stored = "medina,q:houthi,n:7.2,能源";
        Map<String, Double> parsed = EventClusterService.parseEventTokens(stored);

        assertEquals(EventClusterService.W_TITLE, parsed.get("medina"));
        assertEquals(EventClusterService.W_QUOTED, parsed.get("q:houthi"));
        assertEquals(EventClusterService.W_NUMBER, parsed.get("n:7.2"));
        assertEquals(EventClusterService.W_CJK, parsed.get("能源"));
    }

    @Test
    void tagCompatibilityAllowsGeneralButBlocksCrossTopic() {
        assertTrue(EventClusterService.tagsCompatible("SPORTS", "SPORTS"));
        assertTrue(EventClusterService.tagsCompatible("GENERAL", "JUSTICE"));
        assertTrue(EventClusterService.tagsCompatible(null, "TECH"));
        // 体育与司法题材差异过大，几乎不可能是同一事件
        assertFalse(EventClusterService.tagsCompatible("SPORTS", "JUSTICE"));
    }
}
