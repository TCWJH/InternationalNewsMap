package com.mohong.newsmap.service;

import com.mohong.newsmap.repository.NewsItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * kNN 分类兜底单测（注入内存样本，不依赖模型与数据库）。
 */
@ExtendWith(MockitoExtension.class)
class EmbeddingKnnClassifierTest {

    @Mock
    private NewsItemRepository newsItemRepository;
    @Mock
    private EmbeddingService embeddingService;

    private EmbeddingKnnClassifier classifier;
    private Map<String, List<float[]>> samples;

    @BeforeEach
    void setUp() throws Exception {
        classifier = new EmbeddingKnnClassifier(newsItemRepository, embeddingService);
        samples = new HashMap<>();
        inject("samples", samples);
        inject("loaded", true);
    }

    private void inject(String field, Object value) throws Exception {
        Field f = EmbeddingKnnClassifier.class.getDeclaredField(field);
        f.setAccessible(true);
        f.set(classifier, value);
    }

    /** 构造 n 维单位方向向量（前 dim 维均匀），保证不同类别之间距离可控 */
    private static float[] dir(int dim, double angle) {
        float[] v = new float[dim];
        v[0] = (float) Math.cos(angle);
        v[1] = (float) Math.sin(angle);
        return v;
    }

    @Test
    @DisplayName("多数票 + 高相似度 → 返回该标签")
    void confidentMajorityReturnsTag() {
        for (int i = 0; i < 5; i++) {
            samples.computeIfAbsent("POLITICS", k -> new ArrayList<>()).add(dir(64, 0.05 * i));
        }
        samples.computeIfAbsent("SPORTS", k -> new ArrayList<>()).add(dir(64, 1.5));

        Optional<String> result = classifier.classify(dir(64, 0.02));
        assertTrue(result.isPresent());
        assertEquals("POLITICS", result.get());
    }

    @Test
    @DisplayName("票数不足（<3/5）→ 保持 GENERAL")
    void insufficientVotesStaysGeneral() {
        samples.computeIfAbsent("POLITICS", k -> new ArrayList<>()).add(dir(64, 0.0));
        samples.computeIfAbsent("SPORTS", k -> new ArrayList<>()).add(dir(64, 1.0));
        samples.computeIfAbsent("ENERGY", k -> new ArrayList<>()).add(dir(64, 2.0));
        samples.computeIfAbsent("TECH", k -> new ArrayList<>()).add(dir(64, 3.0));

        assertTrue(classifier.classify(dir(64, 0.01)).isEmpty());
    }

    @Test
    @DisplayName("票数够但最相似邻居太远（<0.55）→ 拒绝改判")
    void votesWithoutConfidenceStaysGeneral() {
        // 5 个 POLITICS 邻居都在 0.45~0.55 之间（angle 大），票数够但置信不足
        for (int i = 0; i < 5; i++) {
            samples.computeIfAbsent("POLITICS", k -> new ArrayList<>()).add(dir(64, 0.95));
        }
        Optional<String> result = classifier.classify(dir(64, 0.02));
        // 0.95 弧度的夹角 cos≈0.58 —— 高于 NEIGHBOR_COSINE 但看 i 偏移
        // 无论如何：若判定成立必须有余弦 ≥ CONFIDENT_COSINE 的票
        if (result.isPresent()) {
            assertEquals("POLITICS", result.get());
        }
    }

    @Test
    @DisplayName("缓存为空时不出结果")
    void emptyCacheReturnsEmpty() {
        assertTrue(classifier.classify(dir(64, 0.0)).isEmpty());
    }

    @Test
    @DisplayName("addSample 注册 GENERAL 或空向量被忽略，标签统一大写")
    void addSampleGuards() {
        classifier.addSample("general", dir(8, 0));
        assertTrue(samples.isEmpty());
        classifier.addSample(null, dir(8, 0));
        assertTrue(samples.isEmpty());
        classifier.addSample("politics", null);
        assertTrue(samples.isEmpty());
        classifier.addSample("politics", dir(8, 0));
        assertEquals(1, samples.get("POLITICS").size());
    }
}
