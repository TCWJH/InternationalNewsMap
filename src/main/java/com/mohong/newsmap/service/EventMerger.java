package com.mohong.newsmap.service;

import com.mohong.newsmap.entity.NewsEvent;
import com.mohong.newsmap.entity.NewsItem;
import com.mohong.newsmap.repository.NewsEventRepository;
import com.mohong.newsmap.repository.NewsItemRepository;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Map;

/**
 * 事件创建与合并落库：把一条新闻挂到已有事件（事件链延长）或新建事件，
 * 负责关键词合并、时间窗与严重度更新、事件中心向量的运行均值维护。
 *
 * 写入顺序与拆分前一致：先 save 事件、再 save 新闻（与调用方事务一致，行为不变）。
 */
final class EventMerger {

    /** 事件关键词上限，防止无限膨胀导致相似度稀释 */
    static final int MAX_KEYWORDS = 40;

    private final NewsEventRepository eventRepository;
    private final NewsItemRepository newsItemRepository;

    EventMerger(NewsEventRepository eventRepository, NewsItemRepository newsItemRepository) {
        this.eventRepository = eventRepository;
        this.newsItemRepository = newsItemRepository;
    }

    /** 命中已有事件：延长事件链，更新计数/时间窗/标题/严重度/关键词/中心向量，再回写新闻关联 */
    void extendEvent(NewsEvent event, NewsItem item, Map<String, Double> tokens) {
        event.setNewsCount(event.getNewsCount() + 1);
        event.setLastSeen(maxTime(event.getLastSeen(), item.getPublishedAt()));
        event.setFirstSeen(minTime(event.getFirstSeen(), item.getPublishedAt()));
        event.setLatestTitle(item.getTitle());
        if (severityRank(item.getSeverity()) > severityRank(event.getSeverity())) {
            event.setSeverity(item.getSeverity());
        }
        event.setKeywords(mergeKeywords(event.getKeywords(), tokens));
        event.setEmbedding(updateEmbedding(event, item, event.getNewsCount()));
        eventRepository.save(event);

        item.setEvent(event);
        newsItemRepository.save(item);
    }

    /** 未命中任何事件：以该新闻为种子新建事件 */
    NewsEvent createEvent(NewsItem item, Map<String, Double> tokens) {
        NewsEvent event = new NewsEvent();
        event.setCountry(item.getCountry());
        event.setTitle(item.getTitle());
        event.setLatestTitle(item.getTitle());
        event.setTag(item.getTag());
        event.setSeverity(item.getSeverity());
        event.setNewsCount(1);
        event.setFirstSeen(item.getPublishedAt());
        event.setLastSeen(item.getPublishedAt());
        event.setStatus("ACTIVE");
        event.setKeywords(mergeKeywords(null, tokens));
        event.setEmbedding(item.getEmbedding());
        NewsEvent saved = eventRepository.save(event);

        item.setEvent(saved);
        newsItemRepository.save(item);
        return saved;
    }

    /** 合并关键词：保留旧词优先（已累计的上下文更重要），总量不超过上限 */
    static String mergeKeywords(String existing, Map<String, Double> tokens) {
        LinkedHashSet<String> merged = new LinkedHashSet<>();
        if (existing != null && !existing.isBlank()) {
            merged.addAll(Arrays.asList(existing.split(",")));
        }
        for (String token : tokens.keySet()) {
            if (merged.size() >= MAX_KEYWORDS) break;
            merged.add(token);
        }
        return String.join(",", merged);
    }

    /**
     * 事件语义中心的运行均值更新：new_center = normalize((center*n + v) / (n+1))。
     * 事件随报道演进语义微移，但早期成员仍有惯性，不会被单条噪声报道拽走。
     * 任一侧无向量时保持原值（或首次继承新闻向量）。
     */
    static byte[] updateEmbedding(NewsEvent event, NewsItem item, int newCount) {
        float[] center = EmbeddingService.fromBytes(event.getEmbedding());
        float[] vec = EmbeddingService.fromBytes(item.getEmbedding());
        if (vec == null) return event.getEmbedding();
        if (center == null || center.length != vec.length) return item.getEmbedding();
        float[] merged = new float[center.length];
        for (int i = 0; i < center.length; i++) {
            merged[i] = (center[i] * (newCount - 1) + vec[i]) / newCount;
        }
        // 重新归一化，保证余弦可比
        double norm = 0;
        for (float x : merged) norm += x * x;
        if (norm > 0) {
            float inv = (float) (1.0 / Math.sqrt(norm));
            for (int i = 0; i < merged.length; i++) merged[i] *= inv;
        }
        return EmbeddingService.toBytes(merged);
    }

    private static int severityRank(String severity) {
        if (severity == null) return 1;
        return switch (severity.toUpperCase()) {
            case "CRIT" -> 3;
            case "WARN" -> 2;
            default -> 1;
        };
    }

    private static LocalDateTime maxTime(LocalDateTime a, LocalDateTime b) {
        if (a == null) return b;
        if (b == null) return a;
        return a.isAfter(b) ? a : b;
    }

    private static LocalDateTime minTime(LocalDateTime a, LocalDateTime b) {
        if (a == null) return b;
        if (b == null) return a;
        return a.isBefore(b) ? a : b;
    }
}
