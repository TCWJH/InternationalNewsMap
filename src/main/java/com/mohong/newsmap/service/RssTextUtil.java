package com.mohong.newsmap.service;

import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * RSS/GDELT 文本清洗工具（全静态、无状态）：
 * XML 前处理、HTML 实体反转义、HTML 剥离、标题归一、DOM 文本读取。
 */
final class RssTextUtil {

    private RssTextUtil() {}

    /**
     * XML 前处理：去掉 BOM 与文档前后的杂质。
     * Anadolu 的 feed 前面带了多余内容，标准解析器会直接报「前言中不允许有内容」。
     */
    static String sanitizeXml(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        String s = raw;
        if (s.charAt(0) == '\uFEFF') s = s.substring(1);
        int start = s.indexOf('<');
        int end = s.lastIndexOf('>');
        if (start < 0 || end < start) return s;
        return s.substring(start, end + 1);
    }

    /** 读取元素内单个子标签的文本内容 */
    static String textOf(Element parent, String tag) {
        NodeList nodes = parent.getElementsByTagName(tag);
        return nodes.getLength() == 0 ? "" : nodes.item(0).getTextContent().trim();
    }

    /** 标题归一：反转义 HTML 实体并截掉「 - 来源」后缀 */
    static String normalizeTitle(String title) {
        // RSS 标题常带 HTML 实体（&amp; &quot; &#39; ...），先反转义再截来源后缀
        String normalized = unescapeHtml(title.trim());
        int lastDash = normalized.lastIndexOf(" - ");
        if (lastDash > 0 && (normalized.length() - lastDash - 3) <= 30) {
            normalized = normalized.substring(0, lastDash).trim();
        }
        return normalized;
    }

    /** 剥除 HTML 标签与空白，反转义实体，得到纯文本（用于关键词检测） */
    static String stripHtml(String html) {
        if (html == null || html.isEmpty()) return "";
        return unescapeHtml(html.replaceAll("<[^>]*>", " "))
                .replaceAll("\\s+", " ")
                .trim();
    }

    /**
     * HTML 实体反转义（包私有静态，便于单测）。
     * 只处理常见命名实体与数字实体，不引第三方库——
     * 标题来源是受信任的 RSS XML，这里追求的是展示正确而非防御性解析。
     */
    static String unescapeHtml(String text) {
        if (text == null || text.isEmpty() || text.indexOf('&') < 0) return text;
        String out = text
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&apos;", "'")
                .replace("&#39;", "'")
                .replace("&nbsp;", " ")
                .replace("&ldquo;", "\u201C")
                .replace("&rdquo;", "\u201D")
                .replace("&lsquo;", "\u2018")
                .replace("&rsquo;", "\u2019")
                .replace("&mdash;", "\u2014")
                .replace("&ndash;", "\u2013")
                .replace("&hellip;", "\u2026");
        // 数字实体：&#123; 与 &#x1F600;（先处理已知的 &#39;，这里兜底其余）
        out = decodeNumericEntities(out);
        return out;
    }

    private static final Pattern DEC_ENTITY = Pattern.compile("&#(\\d+);");
    private static final Pattern HEX_ENTITY = Pattern.compile("&#x([0-9a-fA-F]+);");

    /** 十进制/十六进制数字实体 → 字符；非法或超范围的保持原文 */
    private static String decodeNumericEntities(String text) {
        text = decodeNumeric(text, DEC_ENTITY, 10);
        return decodeNumeric(text, HEX_ENTITY, 16);
    }

    private static String decodeNumeric(String text, Pattern pattern, int radix) {
        Matcher matcher = pattern.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            String replacement = matcher.group();
            try {
                int code = Integer.parseInt(matcher.group(1), radix);
                if (Character.isValidCodePoint(code) && code > 0) {
                    replacement = new String(Character.toChars(code));
                }
            } catch (NumberFormatException ignored) {
                // 保持原文
            }
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }
}
