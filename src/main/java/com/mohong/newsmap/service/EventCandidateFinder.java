package com.mohong.newsmap.service;

import com.mohong.newsmap.entity.NewsEvent;
import com.mohong.newsmap.entity.NewsItem;
import com.mohong.newsmap.repository.NewsEventRepository;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 候选事件筛选与打分：同国家 + 活跃窗口内的候选事件，逐条算「词面分 + 向量融合 + 同标签加分」，
 * 返回得分最高者（不判阈值——阈值判定留在 EventClusterService，保持原行为）。
 *
 * 纯读，不写库；不依赖 Spring 容器，由 EventClusterService 在构造时装配。
 */
final class EventCandidateFinder {

    /** 每次匹配的最多候选事件数 */
    static final int CANDIDATE_LIMIT = 120;

    /** 候选匹配结果：命中的事件与其综合得分（best 为 null 时整体为 null） */
    record Match(NewsEvent event, double score) {
    }

    private final NewsEventRepository eventRepository;

    EventCandidateFinder(NewsEventRepository eventRepository) {
        this.eventRepository = eventRepository;
    }

    /**
     * 在候选事件中找与新闻最相似的一个。
     *
     * @param item    待归并新闻（国家与标签参与筛选/加权）
     * @param tokens  新闻词元表（已提取，避免重复计算）
     * @param itemVec 新闻向量，可为 null（模型停用）
     * @param since   事件活跃窗口起点
     * @return 最高分候选；无候选时返回 null
     */
    Match findBest(NewsItem item, Map<String, Double> tokens, float[] itemVec, LocalDateTime since) {
        List<NewsEvent> candidates = eventRepository.findCandidates(
                item.getCountry().getCode(), since, PageRequest.of(0, CANDIDATE_LIMIT));

        NewsEvent best = null;
        double bestScore = 0;

        for (NewsEvent candidate : candidates) {
            // 标签差异过大（如体育 vs 司法）几乎不可能是同一事件，直接跳过；
            // GENERAL 是兜底类，不参与排除，否则一半新闻无法归并。
            if (!EventSimilarity.tagsCompatible(item.getTag(), candidate.getTag())) continue;

            double score = EventSimilarity.similarity(tokens, EventTerms.parseEventTokens(candidate.getKeywords()));
            // 向量通道：与事件语义中心的余弦融合进词面分（模型停用时保持纯词面）
            float[] candVec = EmbeddingService.fromBytes(candidate.getEmbedding());
            score = EventSimilarity.fuse(score, EmbeddingService.cosine(itemVec, candVec));
            if (item.getTag() != null && item.getTag().equalsIgnoreCase(candidate.getTag())) {
                score += EventSimilarity.SAME_TAG_BONUS;
            }
            if (score > bestScore) {
                bestScore = score;
                best = candidate;
            }
        }
        return best == null ? null : new Match(best, bestScore);
    }
}
