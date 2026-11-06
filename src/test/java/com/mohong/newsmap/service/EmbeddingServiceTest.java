package com.mohong.newsmap.service;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * EmbeddingService 集成测试：依赖 models/all-MiniLM-L6-v2/ 下的真实模型文件，
 * 文件缺失时整类跳过（向量功能停用的环境本就存在，测试语义与之一致）。
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EmbeddingServiceTest {

    private static final Path MODEL_DIR = Paths.get("models/all-MiniLM-L6-v2");
    private EmbeddingService service;

    @BeforeAll
    void setUp() {
        Assumptions.assumeTrue(Files.exists(MODEL_DIR.resolve("model.onnx")),
                "模型文件缺失，跳过向量推理测试");
        service = new EmbeddingService();
        assertTrue(service.isAvailable(), "模型文件存在时应可正常加载");
    }

    @Test
    @DisplayName("输出 384 维且已 L2 归一化")
    void embedReturnsNormalized384() {
        float[] vec = service.embed("Government announces new climate policy at summit");
        assertNotNull(vec);
        assertEquals(384, vec.length);
        double norm = 0;
        for (float x : vec) norm += x * x;
        assertEquals(1.0, Math.sqrt(norm), 1e-3);
    }

    @Test
    @DisplayName("相同文本余弦为 1，同事件改写余弦显著高于无关文本")
    void cosineSeparatesRelatedFromUnrelated() {
        float[] a = service.embed("Spain train derailment kills 13 near Madrid");
        float[] rewrite = service.embed("13 dead after passenger train derails outside Madrid");
        float[] unrelated = service.embed("Central bank raises interest rates to fight inflation");

        double cosRewrite = EmbeddingService.cosine(a, rewrite);
        double cosUnrelated = EmbeddingService.cosine(a, unrelated);

        assertEquals(1.0, EmbeddingService.cosine(a, a), 1e-4);
        assertTrue(cosRewrite > cosUnrelated + 0.15,
                "同事件改写 (" + cosRewrite + ") 应显著高于无关文本 (" + cosUnrelated + ")");
        assertTrue(cosRewrite > 0.6, "同事件改写的余弦应足够高，实际 " + cosRewrite);
        assertTrue(cosUnrelated < 0.6, "无关文本的余弦应足够低，实际 " + cosUnrelated);
    }

    @Test
    @DisplayName("批量编码与单条一致，空列表返回空表")
    void batchConsistentWithSingle() {
        List<String> texts = List.of("Earthquake strikes coastal region", "Football team wins championship");
        List<float[]> batch = service.embedBatch(texts);
        assertNotNull(batch);
        assertEquals(2, batch.size());
        float[] single = service.embed(texts.get(0));
        double cos = EmbeddingService.cosine(batch.get(0), single);
        assertTrue(cos > 0.999, "批内与单条推理应一致，实际 " + cos);

        assertTrue(service.embedBatch(List.of()).isEmpty());
    }

    @Test
    @DisplayName("向量与 byte[] 序列化往返无损")
    void byteSerializationRoundTrip() {
        float[] vec = service.embed("Parliament passes budget bill");
        byte[] bytes = EmbeddingService.toBytes(vec);
        assertNotNull(bytes);
        assertEquals(vec.length * 4, bytes.length);
        float[] restored = EmbeddingService.fromBytes(bytes);
        assertEquals(1.0, EmbeddingService.cosine(vec, restored), 1e-5);
    }

    @Test
    @DisplayName("序列化空值处理")
    void byteSerializationNullSafety() {
        assertNull(EmbeddingService.toBytes(null));
        assertNull(EmbeddingService.fromBytes(null));
        assertNull(EmbeddingService.fromBytes(new byte[]{1, 2, 3})); // 非 4 倍数
    }
}
