package com.mohong.newsmap.service;

import com.mohong.newsmap.entity.Country;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 事件内部分节的单测：全部用构造向量（同主题同向量、离题正交向量），
 * 不依赖嵌入模型，判定走 EventClusterService 同一套 fuse 逻辑。
 */
class EventSectionizerTest {

    private static final LocalDateTime T0 = LocalDateTime.of(2026, 11, 1, 8, 0);

    private static Country usa() {
        Country c = new Country();
        c.setCode("USA");
        c.setNameCn("美国");
        c.setNameEn("United States");
        return c;
    }


    /** one-hot 第 dim 维：与 vecAt(0) 正交（cos=0），彼此之间也正交 */
    private static float[] vecAt(int dim) {
        float[] v = new float[8];
        v[dim] = 1;
        return v;
    }

    private static EventSectionizer.Item item(long id, String title, String tag, float[] vec, int minutes) {
        return new EventSectionizer.Item(id, title, null, tag, T0.plusMinutes(minutes), vec);
    }

    @Test
    @DisplayName("成员不足 4 条不分节")
    void tooFewMembers() {
        List<EventSectionizer.Item> items = List.of(
                item(1, "US midterm results live", "POLITICS", vecAt(0), 0),
                item(2, "US midterm election results", "POLITICS", vecAt(0), 5),
                item(3, "Midterm vote count continues", "POLITICS", vecAt(0), 10));
        assertTrue(EventSectionizer.sectionize(items, usa()).isEmpty());
    }

    @Test
    @DisplayName("全部同题只聚成 1 组：不分节")
    void singleGroupNoSections() {
        List<EventSectionizer.Item> items = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            items.add(item(i, "US midterm election results live updates " + i, "POLITICS", vecAt(0), i * 3));
        }
        assertTrue(EventSectionizer.sectionize(items, usa()).isEmpty());
    }

    @Test
    @DisplayName("主簇 + 2 条离题：主簇出节，单条并入收容节")
    void mainGroupPlusStrays() {
        List<EventSectionizer.Item> items = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            items.add(item(i, "US midterm election results live update " + i, "POLITICS", vecAt(0), i * 3));
        }
        // 两条离题：彼此正交、与主簇正交，词面也不共享 → 各自成单成员组 → 收容节
        items.add(item(9, "Alaska senate race remains tight", "POLITICS", vecAt(1), 40));
        items.add(item(10, "Overseas reaction to the election", "POLITICS", vecAt(2), 50));

        List<EventSectionizer.Section> sections = EventSectionizer.sectionize(items, usa());
        assertEquals(2, sections.size());

        assertEquals(5, sections.get(0).newsIds().size());
        assertNotNull(sections.get(0).label(), "主簇应能起出区分词");

        assertNull(sections.get(1).label(), "收容节 label 为 null");
        assertEquals(List.of(9L, 10L), sections.get(1).newsIds(), "收容节按时间升序收两条离题");
    }

    @Test
    @DisplayName("主簇 + 2 条子主题组：两节都起名，主簇在前")
    void subtopicGetsLabel() {
        List<EventSectionizer.Item> items = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            items.add(item(i, "US midterm election results live update " + i, "POLITICS", vecAt(0), i * 3));
        }
        // 子主题：2 条共享 alaska/senate 的成员，向量用同一正交维 → 与主簇 cos=0，组内 cos=1
        items.add(item(9, "Alaska senate race remains tight", "POLITICS", vecAt(1), 40));
        items.add(item(10, "Alaska senate count continues", "POLITICS", vecAt(1), 45));

        List<EventSectionizer.Section> sections = EventSectionizer.sectionize(items, usa());
        assertEquals(2, sections.size());
        assertEquals(5, sections.get(0).newsIds().size(), "主簇在前");
        assertEquals(2, sections.get(1).newsIds().size());
        assertEquals(List.of(9L, 10L), sections.get(1).newsIds());
        assertTrue(sections.get(1).label().contains("ALASKA"),
                "子主题节名应含区分词，实际=" + sections.get(1).label());
    }

    @Test
    @DisplayName("分节覆盖全部成员且互不重叠")
    void sectionsCoverAllWithoutOverlap() {
        List<EventSectionizer.Item> items = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            items.add(item(i, "US midterm election results live update " + i, "POLITICS", vecAt(0), i * 3));
        }
        items.add(item(9, "Alaska senate race remains tight", "POLITICS", vecAt(1), 40));
        items.add(item(10, "Alaska senate count continues", "POLITICS", vecAt(1), 45));
        items.add(item(11, "Overseas reaction to the election", "POLITICS", vecAt(2), 50));

        List<EventSectionizer.Section> sections = EventSectionizer.sectionize(items, usa());
        Set<Long> seen = new HashSet<>();
        sections.forEach(s -> s.newsIds().forEach(id -> assertTrue(seen.add(id), "id 重复: " + id)));
        assertEquals(8, seen.size(), "8 条成员都应被分到节");
    }

    @Test
    @DisplayName("无向量成员进收容节，不参与聚类")
    void noVecGoesToMisc() {
        List<EventSectionizer.Item> items = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            items.add(item(i, "US midterm election results live update " + i, "POLITICS", vecAt(0), i * 3));
        }
        items.add(item(9, "Alaska senate race remains tight", "POLITICS", vecAt(1), 40));
        items.add(item(10, "Alaska senate count continues", "POLITICS", vecAt(1), 45));
        items.add(item(11, "Overseas reaction to the election", null, null, 50));

        List<EventSectionizer.Section> sections = EventSectionizer.sectionize(items, usa());
        EventSectionizer.Section misc = sections.get(sections.size() - 1);
        assertNull(misc.label());
        assertTrue(misc.newsIds().contains(11L), "无向量成员应收容在末节");
        assertEquals(List.of(11L), misc.newsIds(), "9/10 是子主题组，收容节只该有无向量那条");
    }
}
