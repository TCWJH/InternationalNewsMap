package com.mohong.newsmap.service;

import com.mohong.newsmap.entity.NewsEvent;
import com.mohong.newsmap.entity.NewsItem;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 聚类向量融合逻辑单测（纯函数，不依赖模型与数据库）。
 */
class EventClusterServiceFuseTest {

    private static final float NaN = Float.NaN;

    @Test
    @DisplayName("向量不可用（NaN）时行为与旧版纯词面完全一致")
    void nanCosineKeepsLexicalBehavior() {
        assertEquals(0.45, EventClusterServiceFuseTestBridge.fuse(0.45, NaN), 1e-9);
        assertEquals(0.0, EventClusterServiceFuseTestBridge.fuse(0.0, NaN), 1e-9);
    }

    @Test
    @DisplayName("强向量（≥0.82）直接并入：词面为 0 的完全改写也能聚上")
    void strongCosineOverridesZeroLexical() {
        double fused = EventClusterServiceFuseTestBridge.fuse(0.0, 0.85f);
        assertEquals(0.85, fused, 1e-6);
        assertTrue(fused >= EventClusterServiceFuseTestBridge.SIMILARITY_THRESHOLD);
    }

    @Test
    @DisplayName("强向量不压低已有高分词面")
    void strongCosineKeepsHigherLexical() {
        assertEquals(0.90, EventClusterServiceFuseTestBridge.fuse(0.90, 0.85f), 1e-9);
    }

    @Test
    @DisplayName("中等向量（0.72~0.82）需词面沾边（≥0.08）才并入")
    void midCosineRequiresLexicalSupport() {
        // 词面 0：中等向量不产生副作用，退回词面（不会聚）
        assertEquals(0.0, EventClusterServiceFuseTestBridge.fuse(0.0, 0.75f), 1e-9);
        // 词面沾边：融合为向量分（会聚）
        assertEquals(0.75, EventClusterServiceFuseTestBridge.fuse(0.10, 0.75f), 1e-9);
    }

    @Test
    @DisplayName("弱向量（<0.72）不产生任何副作用")
    void weakCosineIsIgnored() {
        assertEquals(0.20, EventClusterServiceFuseTestBridge.fuse(0.20, 0.60f), 1e-9);
        assertEquals(0.0, EventClusterServiceFuseTestBridge.fuse(0.0, 0.60f), 1e-9);
    }

    @Test
    @DisplayName("事件中心运行均值：两次归一化向量的均值仍是单位向量")
    void eventEmbeddingRunningMean() {
        float[] a = new float[]{1f, 0f, 0f};
        float[] b = new float[3];
        b[0] = 0.6f; b[1] = 0.8f; // 已归一化

        NewsEvent event = new NewsEvent();
        event.setEmbedding(EmbeddingService.toBytes(a));
        NewsItem item = new NewsItem();
        item.setEmbedding(EmbeddingService.toBytes(b));

        byte[] updated = EventClusterServiceFuseTestBridge.updateEventEmbedding(event, item, 2);
        float[] center = EmbeddingService.fromBytes(updated);
        double norm = 0;
        for (float x : center) norm += x * x;
        assertEquals(1.0, Math.sqrt(norm), 1e-4);
        // 中心应位于 a 与 b 之间：与两者的余弦都高于 a、b 互相之间的余弦
        double cosA = EmbeddingService.cosine(center, a);
        double cosB = EmbeddingService.cosine(center, b);
        double cosAB = EmbeddingService.cosine(a, b);
        assertTrue(cosA > cosAB && cosB > cosAB,
                "均值中心与两端的余弦都应高于两端互相的余弦");
    }

    @Test
    @DisplayName("事件向量缺省时继承新闻向量；新闻无向量时保持原值")
    void eventEmbeddingFallbacks() {
        NewsEvent event = new NewsEvent(); // 事件无向量
        NewsItem item = new NewsItem();
        item.setEmbedding(EmbeddingService.toBytes(new float[]{0f, 1f, 0f}));
        byte[] inherited = EventClusterServiceFuseTestBridge.updateEventEmbedding(event, item, 1);
        assertEquals(1.0, EmbeddingService.cosine(EmbeddingService.fromBytes(inherited),
                new float[]{0f, 1f, 0f}), 1e-5);

        NewsEvent eventWithVec = new NewsEvent();
        eventWithVec.setEmbedding(EmbeddingService.toBytes(new float[]{1f, 0f, 0f}));
        NewsItem noVec = new NewsItem(); // 新闻无向量
        assertEquals(eventWithVec.getEmbedding(),
                EventClusterServiceFuseTestBridge.updateEventEmbedding(eventWithVec, noVec, 2));
    }

    /** 静态方法都为包私有，借助同包桥接类保持测试文件整洁 */
    static final class EventClusterServiceFuseTestBridge {
        static double SIMILARITY_THRESHOLD = EventClusterService.SIMILARITY_THRESHOLD;
        static double fuse(double lexical, float cosine) {
            return EventClusterService.fuse(lexical, cosine);
        }
        static byte[] updateEventEmbedding(NewsEvent event, NewsItem item, int newCount) {
            return EventClusterService.updateEventEmbedding(event, item, newCount);
        }
        private EventClusterServiceFuseTestBridge() {}
    }
}
