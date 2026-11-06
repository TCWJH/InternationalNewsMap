package com.mohong.newsmap.service;

import ai.djl.huggingface.tokenizers.Encoding;
import ai.djl.huggingface.tokenizers.HuggingFaceTokenizer;
import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 本地向量推理服务：ONNX Runtime 跑 all-MiniLM-L6-v2（384 维，CPU 毫秒级）。
 *
 * 设计要点：
 *  - 模型文件放 models/all-MiniLM-L6-v2/（不进 git），缺失时整个服务降级停用，
 *    分类退回纯关键词、聚类退回纯词面——上层一律容忍 null 向量，功能不中断。
 *  - ONNX 图的输出可能是 [B,S,H]（裸 transformer）或 [B,384]（内嵌 pooling 的导出），
 *    运行时探测自适应：前者手动做 attention-mask 加权 mean pooling。
 *  - 输出手动 pad 到批内最大长度 + L2 归一化，归一化后余弦相似度 = 点积。
 */
@Service
public class EmbeddingService {

    private static final Logger log = LoggerFactory.getLogger(EmbeddingService.class);

    // 字段带默认值：无 Spring 上下文的单测直接 new 也能工作；Spring 启动时按配置覆盖
    @Value("${embedding.model-dir:models/all-MiniLM-L6-v2}")
    private String modelDir = "models/all-MiniLM-L6-v2";

    @Value("${embedding.enabled:true}")
    private boolean enabled = true;

    @Value("${embedding.max-tokens:128}")
    private int maxTokens = 128;

    private final OrtEnvironment env = OrtEnvironment.getEnvironment();
    private final Object initLock = new Object();
    private volatile OrtSession session;
    private volatile HuggingFaceTokenizer tokenizer;
    private volatile boolean available = false;

    public boolean isAvailable() {
        ensureInit();
        return available;
    }

    private void ensureInit() {
        if (available) return;
        synchronized (initLock) {
            if (available || !enabled) return;
            try {
                Path dir = Paths.get(modelDir);
                Path modelPath = dir.resolve("model.onnx");
                Path tokPath = dir.resolve("tokenizer.json");
                if (!Files.exists(modelPath) || !Files.exists(tokPath)) {
                    log.warn("PRTS EMBED: 向量模型缺失 ({}/model.onnx)，向量功能停用，分类与聚类退回词面模式", dir);
                    return;
                }
                tokenizer = newTokenizer(tokPath);
                session = env.createSession(modelPath.toString(), new OrtSession.SessionOptions());
                available = true;
                log.info("PRTS EMBED: 向量模型加载完成 (dir={}, inputs={}, outputs={})",
                        dir, session.getInputNames(), session.getOutputNames());
            } catch (Throwable t) {
                log.warn("PRTS EMBED: 向量模型加载失败，向量功能停用 - {}", t.getMessage());
            }
        }
    }

    /** 带 options 构造 tokenizer；options 键不兼容时退回默认构造（截断在编码后手动做） */
    private HuggingFaceTokenizer newTokenizer(Path tokPath) throws Exception {
        try {
            Map<String, String> options = new HashMap<>();
            options.put("maxLength", String.valueOf(maxTokens));
            options.put("truncation", "true");
            return HuggingFaceTokenizer.newInstance(tokPath, options);
        } catch (Throwable t) {
            log.warn("PRTS EMBED: tokenizer options 不兼容，退回默认构造 - {}", t.getMessage());
            return HuggingFaceTokenizer.newInstance(tokPath);
        }
    }

    /** 单条文本 → L2 归一化向量；服务不可用返回 null */
    public float[] embed(String text) {
        if (!isAvailable()) return null;
        List<float[]> out = embedBatch(List.of(text));
        return (out == null || out.isEmpty()) ? null : out.get(0);
    }

    /**
     * 批量编码。返回与输入等长的向量表（每个已 L2 归一化）；
     * 服务不可用返回 null；空输入返回空表。
     */
    public List<float[]> embedBatch(List<String> texts) {
        if (texts == null || texts.isEmpty()) return new ArrayList<>();
        ensureInit();
        if (!available) return null;

        try {
            List<Encoding> encodings = new ArrayList<>(texts.size());
            for (String text : texts) {
                encodings.add(tokenizer.encode(text == null ? "" : text));
            }
            int batch = encodings.size();
            // pad 到批内最大长度（cap 到 maxTokens），省掉无谓的 128 定长计算
            int maxLen = 1;
            for (Encoding e : encodings) {
                maxLen = Math.max(maxLen, Math.min(e.getIds().length, maxTokens));
            }

            long[][] inputIds = new long[batch][maxLen];
            long[][] attentionMask = new long[batch][maxLen];
            long[][] tokenTypeIds = new long[batch][maxLen];
            for (int b = 0; b < batch; b++) {
                long[] ids = encodings.get(b).getIds();
                long[] mask = encodings.get(b).getAttentionMask();
                int len = Math.min(ids.length, maxTokens);
                for (int s = 0; s < len; s++) {
                    inputIds[b][s] = ids[s];
                    attentionMask[b][s] = mask[s];
                    // tokenTypeIds 部分导出图不需要；缺失时运行端会报错，这里始终提供全 0
                }
            }

            try (OnnxTensor idsTensor = OnnxTensor.createTensor(env, inputIds);
                 OnnxTensor maskTensor = OnnxTensor.createTensor(env, attentionMask);
                 OnnxTensor typesTensor = OnnxTensor.createTensor(env, tokenTypeIds);
                 OrtSession.Result result = runSession(idsTensor, maskTensor, typesTensor)) {

                Object output = result.get(0).getValue();
                List<float[]> vectors = new ArrayList<>(batch);
                if (output instanceof float[][][] hiddenStates) {
                    // [B,S,H]：attention-mask 加权 mean pooling
                    for (int b = 0; b < batch; b++) {
                        vectors.add(meanPool(hiddenStates[b], attentionMask[b]));
                    }
                } else if (output instanceof float[][] sentenceEmbeddings) {
                    // [B,H]：导出图已内嵌 pooling
                    for (float[] v : sentenceEmbeddings) {
                        vectors.add(v);
                    }
                } else {
                    log.warn("PRTS EMBED: 未知的模型输出类型 {}", output == null ? "null" : output.getClass());
                    return null;
                }
                vectors.forEach(EmbeddingService::l2Normalize);
                return vectors;
            }
        } catch (Throwable t) {
            log.warn("PRTS EMBED: 推理失败 (batch={}) - {}", texts.size(), t.getMessage());
            return null;
        }
    }

    /** 部分 ONNX 导出不接受 token_type_ids 输入，探测后按需传入 */
    private OrtSession.Result runSession(OnnxTensor ids, OnnxTensor mask, OnnxTensor types) throws Exception {
        if (session.getInputNames().contains("token_type_ids")) {
            return session.run(Map.of("input_ids", ids, "attention_mask", mask, "token_type_ids", types));
        }
        return session.run(Map.of("input_ids", ids, "attention_mask", mask));
    }

    private static float[] meanPool(float[][] hidden, long[] mask) {
        int dim = hidden[0].length;
        float[] sum = new float[dim];
        float denom = 0f;
        for (int s = 0; s < hidden.length && s < mask.length; s++) {
            if (mask[s] == 0) continue;
            denom += 1f;
            for (int h = 0; h < dim; h++) sum[h] += hidden[s][h];
        }
        if (denom > 0) {
            for (int h = 0; h < dim; h++) sum[h] /= denom;
        }
        return sum;
    }

    private static void l2Normalize(float[] v) {
        float norm = 0f;
        for (float x : v) norm += x * x;
        if (norm <= 0) return;
        norm = (float) Math.sqrt(norm);
        for (int i = 0; i < v.length; i++) v[i] /= norm;
    }

    /** 归一化向量的余弦相似度 = 点积；任一为 null 返回 NaN */
    public static float cosine(float[] a, float[] b) {
        if (a == null || b == null || a.length != b.length) return Float.NaN;
        float dot = 0f;
        for (int i = 0; i < a.length; i++) dot += a[i] * b[i];
        return dot;
    }

    // ============ 向量 ↔ byte[] 序列化（NewsItem.embedding 列，LONGBLOB） ============

    public static byte[] toBytes(float[] vector) {
        if (vector == null) return null;
        ByteBuffer buf = ByteBuffer.allocate(vector.length * 4).order(ByteOrder.LITTLE_ENDIAN);
        for (float x : vector) buf.putFloat(x);
        return buf.array();
    }

    public static float[] fromBytes(byte[] bytes) {
        if (bytes == null || bytes.length % 4 != 0) return null;
        ByteBuffer buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        float[] v = new float[bytes.length / 4];
        for (int i = 0; i < v.length; i++) v[i] = buf.getFloat();
        return v;
    }
}
