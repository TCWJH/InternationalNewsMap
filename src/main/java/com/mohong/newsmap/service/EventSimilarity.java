package com.mohong.newsmap.service;

import java.util.Map;

/**
 * 事件相似度与阈值判定（纯函数，无状态）。
 *
 * 为什么用加权 overlap 系数而不是 Jaccard：
 *  - 标题只有 8~12 个词，Jaccard 的分母会随两侧词元数一起膨胀，
 *    「标题 vs 累积了 40 个词元的事件」天然打不满分，实测导致 92% 的事件只有一条报道；
 *  - overlap 系数（交集权重 / 较小一侧总权重）只看「短的那一侧有多少被覆盖」，
 *    对长度悬殊的两侧公平，正是「这条新闻是否属于该事件」要问的问题。
 *
 * 向量通道（EmbeddingService 可用时）：新闻与事件中心向量的余弦相似度。
 *  - 词面抓不到「换措辞」（停火 vs 休战协议），向量正好互补；
 *  - 融合规则见 fuse()：强向量直接过、中等向量需词面沾边，词面通道行为完全不变。
 *
 * 本类由 EventClusterService 拆分而来，判定逻辑与拆分前逐行一致。
 */
final class EventSimilarity {

    /** 相似度阈值：低于此值视为新事件。用 scripts/dev/cluster_tune.py 在真实库上标定 */
    static final double SIMILARITY_THRESHOLD = 0.30;
    /** 同标签加权：标签一致说明主题相近，给予小额加分 */
    static final double SAME_TAG_BONUS = 0.04;

    // ============ 向量融合阈值 ============

    /** 强向量：余弦达到此值几乎必然同事件，词面为 0（完全改写）也直接并入 */
    static final double STRONG_COSINE = 0.82;
    /** 中等向量下限：配合词面沾边（≥LEXICAL_FOR_COSINE）时并入 */
    static final double COSINE_MIN = 0.72;
    /** 中等向量要求的最低词面分：防止「同题材不同事件」纯靠语义被并掉 */
    static final double LEXICAL_FOR_COSINE = 0.08;

    private EventSimilarity() {
    }

    /**
     * 加权 overlap 系数：交集权重 / 较小一侧总权重。
     * 至少共享 2 个词元才算相关——单个中文二元组或年份偶然命中不足以判定同事件。
     */
    static double similarity(Map<String, Double> item, Map<String, Double> event) {
        if (item == null || event == null || item.isEmpty() || event.isEmpty()) return 0;
        double shared = 0;
        int sharedCount = 0;
        for (Map.Entry<String, Double> e : item.entrySet()) {
            Double w = event.get(e.getKey());
            if (w != null) {
                shared += Math.min(e.getValue(), w);
                sharedCount++;
            }
        }
        if (sharedCount < 2) return 0;
        double denom = Math.min(sum(item), sum(event));
        if (denom <= 0) return 0;
        return shared / denom;
    }

    private static double sum(Map<String, Double> tokens) {
        double total = 0;
        for (double w : tokens.values()) total += w;
        return total;
    }

    /**
     * 词面分与向量余弦的融合（包私有静态，便于单测）。
     * 返回值语义与词面分同尺度（与 SIMILARITY_THRESHOLD/SAME_TAG_BONUS 兼容）：
     *  - 向量不可用（NaN）：原样返回词面分——行为与旧版完全一致；
     *  - 强向量（≥STRONG_COSINE）：直接返回该值（必然过阈值）；
     *  - 中等向量（≥COSINE_MIN）且词面沾边（≥LEXICAL_FOR_COSINE）：返回该值；
     *  - 其余：返回词面分，向量不产生副作用。
     */
    static double fuse(double lexical, float cosine) {
        if (Float.isNaN(cosine)) return lexical;
        if (cosine >= STRONG_COSINE) return Math.max(lexical, cosine);
        if (cosine >= COSINE_MIN && lexical >= LEXICAL_FOR_COSINE) return Math.max(lexical, cosine);
        return lexical;
    }

    /** 标签是否可能属于同一事件：相同、任一为空或任一为 GENERAL 都放行 */
    static boolean tagsCompatible(String a, String b) {
        // 规则抽到 util.TagCompatibility：跨事件对齐与聚类共用同一份判定
        return com.mohong.newsmap.util.TagCompatibility.compatible(a, b);
    }
}
