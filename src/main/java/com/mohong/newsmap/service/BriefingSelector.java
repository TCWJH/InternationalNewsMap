package com.mohong.newsmap.service;

import com.mohong.newsmap.dto.BriefingDTO;
import com.mohong.newsmap.dto.BriefingHighlightDTO;
import com.mohong.newsmap.dto.BriefingSectionDTO;
import com.mohong.newsmap.dto.NewsStatisticsDTO;
import com.mohong.newsmap.entity.NewsEvent;
import com.mohong.newsmap.repository.NewsEventRepository;
import com.mohong.newsmap.repository.NewsItemRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 事件选取与排序计分。
 *
 * 从当日报道聚合出候选事件（含空态、统计、国家分布），按
 * 「严重度权重 × 当日报道数加成 × 事件链长度加成 × 新事件加成」打分，
 * 再用「同主题最多 2 条」的多样性与 8 条头条上限做挑选，最后按主题分组。
 *
 * 打分、理由、头条挑选、分组都是无状态纯函数，便于单元测试直接调用。
 */
class BriefingSelector {

    /** 头条数量 */
    private static final int HIGHLIGHT_LIMIT = 8;
    /** 同一主题在头条里最多占几个位置 */
    private static final int MAX_PER_TAG_IN_HIGHLIGHT = 2;
    /** 每个主题分组最多展示几条 */
    private static final int SECTION_EVENT_LIMIT = 3;
    /** 主题分组最多几个 */
    private static final int SECTION_LIMIT = 6;

    private final NewsItemRepository newsItemRepository;
    private final NewsEventRepository eventRepository;
    private final BriefingComposer composer;

    BriefingSelector(NewsItemRepository newsItemRepository,
                     NewsEventRepository eventRepository,
                     BriefingComposer composer) {
        this.newsItemRepository = newsItemRepository;
        this.eventRepository = eventRepository;
        this.composer = composer;
    }

    /**
     * 构建结果：除 DTO 外带上头条摘要升级所需的标题/摘要映射。
     * upgradePending 表示是否需要调用 LLM（事务提交后再做，避免长事务）。
     */
    record BuildResult(BriefingDTO dto, LocalDate date,
                       Map<Long, String> titleById, Map<Long, String> summaryById,
                       boolean upgradePending) {
        static BuildResult cached(BriefingDTO dto, LocalDate date) {
            return new BuildResult(dto, date, Map.of(), Map.of(), false);
        }
    }

    /** 构建简报内容（由 {@link BriefingService} 在事务内调用） */
    BuildResult build(LocalDate date, LocalDate today) {
        LocalDateTime start = date.atStartOfDay();
        LocalDateTime end = start.plusDays(1);

        BriefingDTO dto = new BriefingDTO();
        dto.setDate(date.format(BriefingService.DATE_FMT));
        dto.setFrozen(date.isBefore(today));
        dto.setGeneratedAt(LocalDateTime.now(BriefingService.ZONE).format(BriefingService.TIME_FMT));

        BriefingDTO.Stats stats = new BriefingDTO.Stats();

        // 当日事件聚合：eventId -> [报道数, 最早, 最新]
        Map<Long, long[]> aggregates = new HashMap<>();
        Map<Long, LocalDateTime> lastSeenMap = new HashMap<>();
        for (Object[] row : newsItemRepository.aggregateEventByRange(start, end)) {
            Long eventId = ((Number) row[0]).longValue();
            long count = ((Number) row[1]).longValue();
            aggregates.put(eventId, new long[]{count});
            lastSeenMap.put(eventId, (LocalDateTime) row[3]);
        }

        // 当日 (eventId, newsId) 对，按时间升序
        Map<Long, List<Long>> newsIdsByEvent = new LinkedHashMap<>();
        for (Object[] row : newsItemRepository.findEventNewsPairs(start, end)) {
            Long eventId = ((Number) row[0]).longValue();
            Long newsId = ((Number) row[1]).longValue();
            newsIdsByEvent.computeIfAbsent(eventId, k -> new ArrayList<>()).add(newsId);
        }

        // 严重度分布 + 国家分布
        int newsCount = 0;
        int critCount = 0;
        for (Object[] row : newsItemRepository.countSeverityByRange(start, end)) {
            int c = ((Number) row[1]).intValue();
            newsCount += c;
            if ("CRIT".equals(row[0])) critCount += c;
        }
        List<NewsStatisticsDTO.CountryNewsCount> countries = new ArrayList<>();
        for (Object[] row : newsItemRepository.countCountryByRange(start, end)) {
            countries.add(new NewsStatisticsDTO.CountryNewsCount(
                    (String) row[0], (String) row[1], ((Number) row[2]).intValue()));
        }

        stats.setNewsCount(newsCount);
        stats.setCritCount(critCount);
        stats.setCountryCount(countries.size());

        // 空态判定以「当日报道数」为准：可能存在有新闻但都未归入事件的情况，
        // 此时 aggregates 为空但 stats.newsCount > 0，不应显示"暂无采集数据"
        if (newsCount == 0) {
            dto.setEmpty(true);
            stats.setEventCount(0);
            dto.setStats(stats);
            dto.setSignals(List.of("该日暂无采集数据"));
            dto.setHighlights(List.of());
            dto.setSections(List.of());
            dto.setCountries(List.of());
            return new BuildResult(dto, date, Map.of(), Map.of(), false);
        }

        // 事件 -> 标题映射（一句话摘要用），一次批量查询避免逐事件查库
        Set<Long> allNewsIds = new HashSet<>();
        for (List<Long> ids : newsIdsByEvent.values()) allNewsIds.addAll(ids);
        Map<Long, String> titleById = new HashMap<>();
        Map<Long, String> summaryById = new HashMap<>();
        if (!allNewsIds.isEmpty()) {
            for (Object[] row : newsItemRepository.findIdTitleSummaryPairs(allNewsIds)) {
                Long id = ((Number) row[0]).longValue();
                titleById.put(id, (String) row[1]);
                if (row[2] != null) summaryById.put(id, (String) row[2]);
            }
        }

        List<NewsEvent> events = eventRepository.findAllWithCountryByIds(aggregates.keySet());
        Map<Long, NewsEvent> eventById = events.stream()
                .collect(Collectors.toMap(NewsEvent::getId, e -> e));

        // 组装候选
        List<BriefingHighlightDTO> candidates = new ArrayList<>();
        int newEventCount = 0;
        for (Map.Entry<Long, long[]> entry : aggregates.entrySet()) {
            NewsEvent event = eventById.get(entry.getKey());
            if (event == null) continue;
            int todayReports = (int) entry.getValue()[0];
            boolean isNew = event.getFirstSeen() != null
                    && !event.getFirstSeen().toLocalDate().isBefore(date);
            if (isNew) newEventCount++;
            candidates.add(composer.toHighlight(event, todayReports, isNew,
                    newsIdsByEvent.get(event.getId()), lastSeenMap.get(event.getId()), date,
                    titleById, summaryById));
        }

        candidates.sort(Comparator.comparingDouble(BriefingHighlightDTO::getScore).reversed());

        dto.setHighlights(pickHighlights(candidates));
        dto.setSections(buildSections(candidates, dto.getHighlights()));
        dto.setCountries(countries.size() > 8 ? new ArrayList<>(countries.subList(0, 8)) : countries);

        stats.setEventCount(candidates.size());
        stats.setNewEventCount(newEventCount);
        stats.setUpdatedEventCount(candidates.size() - newEventCount);
        dto.setStats(stats);
        dto.setSignals(BriefingComposer.buildSignals(stats, countries, candidates));
        dto.setEmpty(false);

        // 只有「有头条且至少一条头条由 ≥2 篇报道支撑」时才值得调 LLM
        boolean upgradePending = dto.getHighlights() != null && dto.getHighlights().stream()
                .anyMatch(h -> h.getNewsIds() != null && h.getNewsIds().size() >= 2);
        return new BuildResult(dto, date, titleById, summaryById, upgradePending);
    }

    /**
     * 头条挑选：先按分数排序，再用「同主题最多 2 条」的贪心策略保证覆盖面；
     * 若凑不满额，再从落选名单里按分数补足（宁可重复主题，也不要空位）。
     */
    static List<BriefingHighlightDTO> pickHighlights(List<BriefingHighlightDTO> sorted) {
        List<BriefingHighlightDTO> picked = new ArrayList<>();
        Map<String, Integer> tagUsed = new HashMap<>();
        List<BriefingHighlightDTO> skipped = new ArrayList<>();

        for (BriefingHighlightDTO item : sorted) {
            if (picked.size() >= HIGHLIGHT_LIMIT) break;
            String tag = item.getTag() == null ? "GENERAL" : item.getTag();
            int used = tagUsed.getOrDefault(tag, 0);
            if (used >= MAX_PER_TAG_IN_HIGHLIGHT) {
                skipped.add(item);
                continue;
            }
            tagUsed.put(tag, used + 1);
            picked.add(item);
        }
        for (BriefingHighlightDTO item : skipped) {
            if (picked.size() >= HIGHLIGHT_LIMIT) break;
            picked.add(item);
        }
        return picked;
    }

    /** 按主题分组，剔除已进头条的事件，避免同一屏重复出现 */
    static List<BriefingSectionDTO> buildSections(List<BriefingHighlightDTO> sorted,
                                                  List<BriefingHighlightDTO> highlights) {
        Set<Long> highlighted = highlights.stream()
                .map(BriefingHighlightDTO::getEventId)
                .collect(Collectors.toSet());

        Map<String, List<BriefingHighlightDTO>> byTag = new LinkedHashMap<>();
        for (BriefingHighlightDTO item : sorted) {
            if (highlighted.contains(item.getEventId())) continue;
            byTag.computeIfAbsent(item.getTag() == null ? "GENERAL" : item.getTag(),
                    k -> new ArrayList<>()).add(item);
        }

        return byTag.entrySet().stream()
                .map(entry -> {
                    BriefingSectionDTO section = new BriefingSectionDTO();
                    section.setTag(entry.getKey());
                    List<BriefingHighlightDTO> items = entry.getValue();
                    section.setEventCount(items.size());
                    section.setNewsCount(items.stream().mapToInt(BriefingHighlightDTO::getTodayReports).sum());
                    section.setEvents(items.size() > SECTION_EVENT_LIMIT
                            ? new ArrayList<>(items.subList(0, SECTION_EVENT_LIMIT))
                            : items);
                    return section;
                })
                .sorted(Comparator.comparingInt(BriefingSectionDTO::getNewsCount).reversed())
                .limit(SECTION_LIMIT)
                .collect(Collectors.toList());
    }

    /**
     * 排序理由：把 score 的各因子翻译成人话，让用户知道为什么这条排在前面。
     * 最多取 3 条，避免标注本身喧宾夺主。
     */
    static List<String> explain(BriefingHighlightDTO item, boolean isNew) {
        List<String> reasons = new ArrayList<>();
        String sev = item.getSeverity() == null ? "STBL" : item.getSeverity();
        if ("CRIT".equals(sev)) reasons.add("危急");
        if (item.getTodayReports() >= 2) reasons.add("当日 " + item.getTodayReports() + " 条报道");
        if (item.getTrackedDays() > 1) reasons.add("已追踪 " + item.getTrackedDays() + " 天");
        if (isNew) reasons.add("新事件");
        return reasons.size() > 3 ? new ArrayList<>(reasons.subList(0, 3)) : reasons;
    }

    /**
     * 排序分：严重度 × 当日报道加成 × 事件链加成 × 新事件加成。
     *
     * 权重取舍：严重度是「要不要看」的第一判据，因此底分给得重（CRIT 5 / WARN 2.6 / STBL 1），
     * 但持续发酵的事件（当日多条、链很长）可以反超一条孤立的危急消息——
     * 这正是「今日动向」应该体现的东西：持续发生的比一闪而过的更重要。
     */
    static double score(BriefingHighlightDTO item, boolean isNew) {
        double severityWeight = switch (item.getSeverity() == null ? "STBL" : item.getSeverity()) {
            case "CRIT" -> 5.0;
            case "WARN" -> 2.6;
            default -> 1.0;
        };
        double todayBoost = 1 + Math.min(item.getTodayReports(), 5) * 0.4;
        double chainBoost = 1 + Math.min(Math.max(item.getTotalReports() - 1, 0), 8) * 0.12;
        double newBoost = isNew ? 1.25 : 1.0;
        return severityWeight * todayBoost * chainBoost * newBoost;
    }
}
