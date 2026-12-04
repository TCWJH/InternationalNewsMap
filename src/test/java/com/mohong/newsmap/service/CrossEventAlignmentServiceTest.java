package com.mohong.newsmap.service;

import com.mohong.newsmap.service.CrossEventAlignmentService.Snapshot;
import com.mohong.newsmap.service.CrossEventAlignmentService.Suggestion;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 判定层单测：只验证「两个视角事件该不该合并」，不碰仓库与事务。
 *
 * <p>阈值语义（设计文档 3.3，P1 实测后修订）：
 * 纯向量 cos ≥ 0.78 → HIGH；threshold ≤ cos &lt; 0.78 → FUZZY；都不满足 → 不产建议。
 * 共享实体锚点<b>不再参与 verdict 判定</b>，只在排序时作为 {@code ANCHOR_BONUS} 加分。
 *
 * <p>注意浮点边界：{@code EmbeddingService.cosine} 返回 float，{@code (float) 0.78} 实际是
 * 0.77999997，与 double 常量 0.78 比较会判为「未过线」。所以边界用例取 0.79/0.77，
 * 不要写成恰好 0.78 —— 那不是被测逻辑的问题。
 */
class CrossEventAlignmentServiceTest {

    private static final double THRESHOLD = 0.75;

    /** 单位向量：与 {1,0} 的点积即 cos */
    private static float[] vec(double cos) {
        return new float[]{(float) cos, (float) Math.sqrt(Math.max(0, 1 - cos * cos))};
    }

    private static Snapshot snap(long id, String tag, String subject, Set<String> anchors, double cos) {
        return new Snapshot(id, "事件标题 " + id, tag, "US", subject, "INSTITUTION", anchors, vec(cos));
    }

    private static Snapshot snapIn(long id, String tree, String tag, String subject,
                                   Set<String> anchors, double cos) {
        return new Snapshot(id, "事件标题 " + id, tag, tree, subject, "INSTITUTION", anchors, vec(cos));
    }

    private static Suggestion sug(double score, List<String> anchors) {
        return new Suggestion(1, "视角 A", "US", "USA", "机构",
                2, "视角 B", "GB", "UK", "机构",
                score, anchors, "HIGH");
    }

    // ==================== verdict ====================

    @Test
    @DisplayName("向量 0.9 + 共享锚点 → 高置信")
    void highConfidenceWithAnchor() {
        Suggestion s = CrossEventAlignmentService.judgeForTest(
                snap(1, "POLITICS", "USA", Set.of("trump", "tariff"), 1.0),
                snap(2, "POLITICS", "UK", Set.of("trump", "downing street"), 0.9),
                THRESHOLD);
        assertNotNull(s);
        assertEquals("HIGH", s.verdict());
        assertEquals(0.9, s.score(), 1e-6);
        assertEquals(Set.of("trump"), Set.copyOf(s.sharedAnchors()));
    }

    @Test
    @DisplayName("向量过线即高置信，无共享锚点也是——锚点已从硬门降级为加分项")
    void highConfidenceWithoutAnchor() {
        Suggestion s = CrossEventAlignmentService.judgeForTest(
                snap(1, "ECONOMY", "USA", Set.of("trump"), 1.0),
                snap(2, "ECONOMY", "GERMANY", Set.of("bundesbank"), 0.9),
                THRESHOLD);
        assertNotNull(s);
        assertEquals("HIGH", s.verdict());
        assertEquals(0, s.sharedAnchors().size());
    }

    @Test
    @DisplayName("0.79 已过新高阈值 → 高置信（0.82 时代这里只有模糊带）")
    void justAboveNewThresholdIsHigh() {
        Suggestion s = CrossEventAlignmentService.judgeForTest(
                snap(1, "SPORTS", "CANADA", Set.of(), 1.0),
                snap(2, "SPORTS", "RUSSIA", Set.of(), 0.79),
                THRESHOLD);
        assertNotNull(s);
        assertEquals("HIGH", s.verdict());
    }

    @Test
    @DisplayName("0.77 未过高阈值，即使有共享锚点也只是模糊带——锚点不再能救场")
    void belowNewThresholdStaysFuzzyEvenWithAnchor() {
        Suggestion s = CrossEventAlignmentService.judgeForTest(
                snap(1, "DEFENSE", "USA", Set.of("pentagon"), 1.0),
                snap(2, "DEFENSE", "RUSSIA", Set.of("pentagon", "kremlin"), 0.77),
                THRESHOLD);
        assertNotNull(s);
        assertEquals("FUZZY", s.verdict());
        assertEquals(1, s.sharedAnchors().size());
    }

    // ==================== 排序加分 ====================

    @Test
    @DisplayName("同分时锚点命中排在前面")
    void anchorBreaksTie() {
        double withAnchor = CrossEventAlignmentService.rank(sug(0.78, List.of("iran")));
        double without = CrossEventAlignmentService.rank(sug(0.78, List.of()));
        assertTrue(withAnchor > without, "锚点应作为加分项影响排序");
        assertEquals(0.02, withAnchor - without, 1e-9);
    }

    @Test
    @DisplayName("加分幅度很小，压不过真实分差（0.80 无锚点仍高于 0.77 有锚点）")
    void anchorBonusDoesNotOutweighRealGap() {
        assertTrue(CrossEventAlignmentService.rank(sug(0.80, List.of()))
                > CrossEventAlignmentService.rank(sug(0.77, List.of("iran"))));
    }

    @Test
    @DisplayName("加分不污染展示分数")
    void rankDoesNotMutateScore() {
        Suggestion s = sug(0.78, List.of("iran"));
        assertEquals(0.78, s.score(), 1e-9);
        CrossEventAlignmentService.rank(s);
        assertEquals(0.78, s.score(), 1e-9);
    }

    // ==================== 过滤条件 ====================

    @Test
    @DisplayName("同主体国不比——同国家归并仍走现有 attachToEvent")
    void sameSubjectCountryIsSkipped() {
        assertNull(CrossEventAlignmentService.judgeForTest(
                snap(1, "POLITICS", "USA", Set.of("trump"), 1.0),
                snap(2, "POLITICS", "USA", Set.of("trump"), 0.99),
                THRESHOLD));
    }

    @Test
    @DisplayName("主体国未知（推导不出）不比，避免噪声")
    void unknownSubjectIsSkipped() {
        assertNull(CrossEventAlignmentService.judgeForTest(
                snap(1, "POLITICS", null, Set.of("trump"), 1.0),
                snap(2, "POLITICS", "UK", Set.of("trump"), 0.99),
                THRESHOLD));
    }

    @Test
    @DisplayName("向量低于扫描下界不产建议")
    void lowCosineRejected() {
        assertNull(CrossEventAlignmentService.judgeForTest(
                snap(1, "POLITICS", "USA", Set.of("trump"), 1.0),
                snap(2, "POLITICS", "UK", Set.of("trump"), 0.6),
                THRESHOLD));
    }

    @Test
    @DisplayName("同主体国但分属不同记录树 → 要比（全球流的「美联储降息」vs 美国的同题事件）")
    void sameSubjectInDifferentTreesIsCompared() {
        Suggestion s = CrossEventAlignmentService.judgeForTest(
                snapIn(1, "GLOBAL", "ECONOMY", "USA", Set.of("fed"), 1.0),
                snapIn(2, "US", "ECONOMY", "USA", Set.of("fed"), 0.9),
                THRESHOLD);
        assertNotNull(s, "全球流与美国同题事件必须能对上，否则两层结构看不到这种跨树视角");
        assertEquals("HIGH", s.verdict());
    }

    @Test
    @DisplayName("同主体国且同一记录树 → 不比（同一棵树内部交给 attachToEvent）")
    void sameSubjectInSameTreeIsSkipped() {
        assertNull(CrossEventAlignmentService.judgeForTest(
                snapIn(1, "US", "POLITICS", "USA", Set.of("trump"), 1.0),
                snapIn(2, "US", "POLITICS", "USA", Set.of("trump"), 0.99),
                THRESHOLD));
    }

    @Test
    @DisplayName("标签不兼容不产建议（GENERAL 除外）")
    void incompatibleTagsRejected() {
        assertNull(CrossEventAlignmentService.judgeForTest(
                snap(1, "SPORTS", "USA", Set.of("trump"), 1.0),
                snap(2, "TECH", "UK", Set.of("trump"), 0.95),
                THRESHOLD));
        assertNotNull(CrossEventAlignmentService.judgeForTest(
                snap(1, "GENERAL", "USA", Set.of("trump"), 1.0),
                snap(2, "TECH", "UK", Set.of("trump"), 0.95),
                THRESHOLD));
    }
}
