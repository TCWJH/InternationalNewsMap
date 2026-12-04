package com.mohong.newsmap.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 实体锚点是跨事件对齐的硬门，抽多抽少都直接影响误并率：
 * 抽太泛（国家名、通用词）→ 什么都能命中；抽太少 → 真事件对不上。
 */
class EntityAnchorExtractorTest {

    @Test
    @DisplayName("连续大写专名合并成一个锚点，遇到小写词即断开")
    void mergesCapitalizedRun() {
        Set<String> anchors = EntityAnchorExtractor.extract(
                "Donald Trump meets Kim Jong Un in Singapore");
        assertTrue(anchors.contains("donald trump"), "两个连续专名应合并：" + anchors);
        assertTrue(anchors.contains("kim jong un"), "含小写介词时仍应合并：" + anchors);
        assertTrue(anchors.contains("singapore"), "单专名也应保留：" + anchors);
        assertFalse(anchors.contains("meets"), "小写词不应成为锚点：" + anchors);
    }

    @Test
    @DisplayName("裸国名/形容词被剔除——它们是对齐双方的共同背景，不是区分点")
    void dropsBareCountryNames() {
        Set<String> anchors = EntityAnchorExtractor.extract("China and Russia veto the resolution");
        assertFalse(anchors.contains("china"), "裸国名不应作为锚点：" + anchors);
        assertFalse(anchors.contains("russia"), "裸国名不应作为锚点：" + anchors);
    }

    @Test
    @DisplayName("带修饰的国名保留（North Korea 与 South Korea 是不同主体）")
    void keepsQualifiedCountryName() {
        Set<String> anchors = EntityAnchorExtractor.extract(
                "North Korea fires ballistic missile over Japan");
        assertTrue(anchors.contains("north korea"), "带修饰的国名有区分度：" + anchors);
    }

    @Test
    @DisplayName("型号数字保留，年份不保留（2026 几乎出现在所有新闻里）")
    void keepsModelNumberNotYear() {
        Set<String> anchors = EntityAnchorExtractor.extract("Boeing 737 grounded after 2026 incident");
        assertTrue(anchors.contains("737"), "型号应保留：" + anchors);
        assertFalse(anchors.contains("2026"), "年份不应作为锚点：" + anchors);
    }

    @Test
    @DisplayName("标题末尾的来源后缀不参与抽取")
    void stripsSourceSuffix() {
        Set<String> anchors = EntityAnchorExtractor.extract("Trump wins New Hampshire primary - BBC News");
        assertTrue(anchors.contains("trump"), "主体专名应保留：" + anchors);
        assertFalse(anchors.stream().anyMatch(a -> a.contains("bbc")), "来源媒体不应成为锚点：" + anchors);
    }

    @Test
    @DisplayName("句首停用词被剥离，但句首专名保留")
    void dropsLeadingStopWord() {
        Set<String> anchors = EntityAnchorExtractor.extract("After Trump tariff threat, markets fall");
        assertTrue(anchors.contains("trump"), "句首专名前不能因停用词被连带丢弃：" + anchors);
        assertFalse(anchors.contains("after"), "停用词不应成为锚点：" + anchors);
    }

    @Test
    @DisplayName("共享锚点只保留交集")
    void sharedReturnsIntersection() {
        Set<String> shared = EntityAnchorExtractor.shared(
                Set.of("trump", "tariff"), Set.of("trump", "musk"));
        assertEquals(Set.of("trump"), shared);
    }

    @Test
    @DisplayName("空标题返回空集合，不抛异常")
    void handlesBlankInput() {
        assertTrue(EntityAnchorExtractor.extract(null).isEmpty());
        assertTrue(EntityAnchorExtractor.extract("   ").isEmpty());
    }
}
