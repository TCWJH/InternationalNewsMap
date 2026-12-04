package com.mohong.newsmap.util;

/**
 * 标签兼容判定：两个事件能否视为同一类别。
 *
 * <p>GENERAL 是兜底标签（判不出具体类别时使用），语义上「未定」，因此与任何标签兼容；
 * 其余标签必须完全相同。抽成独立工具类而不是留在 EventClusterService 里，
 * 是为了让跨事件对齐、聚类两条链路共用同一份规则，也便于单测（不牵入 Spring 依赖）。
 */
public final class TagCompatibility {

    private TagCompatibility() {}

    public static boolean compatible(String a, String b) {
        if (a == null || b == null) return true;
        if (a.equalsIgnoreCase(b)) return true;
        return "GENERAL".equalsIgnoreCase(a) || "GENERAL".equalsIgnoreCase(b);
    }
}
