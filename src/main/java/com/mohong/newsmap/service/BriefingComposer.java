package com.mohong.newsmap.service;

import com.mohong.newsmap.dto.BriefingDTO;
import com.mohong.newsmap.dto.BriefingHighlightDTO;
import com.mohong.newsmap.dto.NewsStatisticsDTO;
import com.mohong.newsmap.entity.NewsEvent;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 文本摘要合成：把事件的多条报道合成为一句话摘要（TextRank 抽取 2 句 / 真实摘要 / 标题拼接），
 * 并负责头条 DTO 的装配、排序理由与顶部信号文案。
 *
 * 摘要策略（保持既有行为）：
 *  - 事件有 ≥2 条真实摘要 → TextRank 抽取 2 句生成「事件级摘要」（多条报道的全貌）；
 *  - 只有 1 条真实摘要 → 直接用（截 120 字）；
 *  - 没有真实摘要 → 退回「当日最新 3 条标题拼接」；
 *  - 只有 1 条报道且没有真实摘要时，标题本身就是摘要，返回 null 不重复展示。
 */
class BriefingComposer {

    private final TextRankService textRankService;

    BriefingComposer(TextRankService textRankService) {
        this.textRankService = textRankService;
    }

    /** 事件 → 头条 DTO（含摘要、追踪天数、徽标、分数与理由） */
    BriefingHighlightDTO toHighlight(NewsEvent event, int todayReports, boolean isNew,
                                     List<Long> newsIds, LocalDateTime lastSeen, LocalDate date,
                                     Map<Long, String> titleById, Map<Long, String> summaryById) {
        BriefingHighlightDTO dto = new BriefingHighlightDTO();
        dto.setEventId(event.getId());
        dto.setTitle(event.getTitle());
        dto.setLatestTitle(event.getLatestTitle());
        dto.setTag(event.getTag());
        dto.setSeverity(event.getSeverity());
        dto.setCountryCode(event.getCountry() != null ? event.getCountry().getCode() : null);
        dto.setCountryName(event.getCountry() != null ? event.getCountry().getNameCn() : null);
        dto.setTodayReports(todayReports);
        dto.setTotalReports(event.getNewsCount() == null ? todayReports : event.getNewsCount());
        dto.setNewsIds(newsIds == null ? List.of() : newsIds);
        dto.setLastSeen(lastSeen != null ? lastSeen.format(BriefingService.TIME_FMT) : null);
        dto.setSummary(buildSummary(newsIds, titleById, summaryById, textRankService));

        long trackedDays = 1;
        if (event.getFirstSeen() != null) {
            LocalDate first = event.getFirstSeen().toLocalDate();
            LocalDate last = event.getLastSeen() != null ? event.getLastSeen().toLocalDate() : date;
            trackedDays = Math.max(1, ChronoUnit.DAYS.between(first, last) + 1);
        }
        dto.setTrackedDays(trackedDays);

        if (isNew) {
            dto.setBadge("NEW");
        } else if (todayReports > 1 || trackedDays > 1) {
            dto.setBadge("UPDATE");
        } else {
            dto.setBadge("ONGOING");
        }
        dto.setScore(BriefingSelector.score(dto, isNew));
        dto.setReasons(BriefingSelector.explain(dto, isNew));
        return dto;
    }

    /** 兼容入口：不依赖 TextRank 的摘要（仅真实摘要 / 标题拼接两档） */
    static String buildSummary(List<Long> newsIds, Map<Long, String> titleById, Map<Long, String> summaryById) {
        return buildSummary(newsIds, titleById, summaryById, null);
    }

    static String buildSummary(List<Long> newsIds, Map<Long, String> titleById,
                               Map<Long, String> summaryById, TextRankService textRank) {
        if (newsIds == null || newsIds.isEmpty()) return null;

        // 从新到旧收集真实摘要（最多 5 条，够 TextRank 挑句子）
        List<String> realSummaries = new ArrayList<>();
        if (summaryById != null) {
            for (int i = newsIds.size() - 1; i >= 0 && realSummaries.size() < 5; i--) {
                String s = summaryById.get(newsIds.get(i));
                if (s != null && !s.isBlank()) realSummaries.add(s.trim());
            }
        }

        if (realSummaries.size() >= 2 && textRank != null) {
            String extracted = textRank.summarize(realSummaries, 2);
            if (extracted != null && !extracted.isBlank()) return extracted;
        }
        if (!realSummaries.isEmpty()) {
            String text = realSummaries.get(0);
            return text.length() > 120 ? text.substring(0, 118) + "…" : text;
        }

        if (newsIds.size() < 2) return null;
        int from = Math.max(0, newsIds.size() - 3);
        StringBuilder sb = new StringBuilder();
        Set<String> seen = new LinkedHashSet<>();
        for (Long id : newsIds.subList(from, newsIds.size())) {
            String t = titleById.get(id);
            if (t == null || t.isBlank()) continue;
            String trimmed = t.length() > 60 ? t.substring(0, 60) + "…" : t;
            if (seen.add(trimmed)) {
                if (sb.length() > 0) sb.append("；");
                sb.append(trimmed);
            }
        }
        return sb.length() == 0 ? null : sb.toString();
    }

    /** 顶部信号文案：当日规模、新/更新事件、危急提示、最活跃区域、领域覆盖，最多 4 条 */
    static List<String> buildSignals(BriefingDTO.Stats stats,
                                     List<NewsStatisticsDTO.CountryNewsCount> countries,
                                     List<BriefingHighlightDTO> candidates) {
        List<String> signals = new ArrayList<>();
        signals.add(String.format("当日 %d 条报道，涉及 %d 个国家/地区",
                stats.getNewsCount(), stats.getCountryCount()));
        signals.add(String.format("%d 起新事件首次出现，%d 起既有事件有新进展",
                stats.getNewEventCount(), stats.getUpdatedEventCount()));
        if (stats.getCritCount() > 0) {
            signals.add(String.format("其中 %d 条为危急级别，建议优先关注", stats.getCritCount()));
        }
        if (!countries.isEmpty()) {
            NewsStatisticsDTO.CountryNewsCount top = countries.get(0);
            signals.add(String.format("最活跃区域：%s（%d 条）", top.getNameCn(), top.getCount()));
        }
        long tagCount = candidates.stream()
                .map(BriefingHighlightDTO::getTag)
                .filter(Objects::nonNull)
                .distinct()
                .count();
        if (tagCount > 1) {
            signals.add(String.format("动向覆盖 %d 个领域", tagCount));
        }
        return signals.size() > 4 ? new ArrayList<>(signals.subList(0, 4)) : signals;
    }
}
