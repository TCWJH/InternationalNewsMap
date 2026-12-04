package com.mohong.newsmap.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mohong.newsmap.dto.BriefingDTO;
import com.mohong.newsmap.dto.BriefingHighlightDTO;
import com.mohong.newsmap.dto.BriefingSectionDTO;
import com.mohong.newsmap.dto.NewsStatisticsDTO;
import com.mohong.newsmap.entity.DailyBriefing;
import com.mohong.newsmap.entity.NewsEvent;
import com.mohong.newsmap.repository.DailyBriefingRepository;
import com.mohong.newsmap.repository.NewsEventRepository;
import com.mohong.newsmap.repository.NewsItemRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

/**
 * 每日简报（核心目标：方便每天了解世界发生了什么）。
 *
 * 数据来源：已有的事件聚类结果。一天之内「有报道推进」的事件，就是这一天世界的动向。
 * 排序公式（可在 {@link #score} 调整）：
 *   严重度权重 × 当日报道数加成 × 事件链长度加成 × 新事件加成
 * 再加一层多样性约束：同一主题最多占 2 个位置，避免头条被同一话题刷屏。
 *
 * 快照语义：历史日期生成一次即冻结；当天允许每 15 分钟刷新一次（页面标注「数据截至」），
 * 否则一天里随着采集不断变化，用户会觉得「昨天看的内容和今天不一样」。
 */
@Service
public class BriefingService {

    private static final Logger log = LoggerFactory.getLogger(BriefingService.class);

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** 头条数量 */
    private static final int HIGHLIGHT_LIMIT = 8;
    /** 同一主题在头条里最多占几个位置 */
    private static final int MAX_PER_TAG_IN_HIGHLIGHT = 2;
    /** 每个主题分组最多展示几条 */
    private static final int SECTION_EVENT_LIMIT = 3;
    /** 主题分组最多几个 */
    private static final int SECTION_LIMIT = 6;
    /** 当天快照的刷新间隔（分钟） */
    private static final long TODAY_REFRESH_MINUTES = 15;

    private final NewsItemRepository newsItemRepository;
    private final NewsEventRepository eventRepository;
    private final DailyBriefingRepository briefingRepository;
    private final ObjectMapper objectMapper;
    private final TextRankService textRankService;
    private final LLMService llmService;
    private final TransactionTemplate txTemplate;
    /** 头条摘要升级专用单线程池：LLM 慢（每条约 10s），不能挡住简报接口的首屏响应 */
    private final ExecutorService llmUpgradePool = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "briefing-llm-upgrade");
        t.setDaemon(true);
        return t;
    });
    /** 同一时刻只允许一个升级任务，避免并发请求重复烧配额 */
    private final AtomicBoolean upgradeRunning = new AtomicBoolean(false);
    /**
     * 事件摘要缓存：key=eventId，value=[报道数签名, LLM 摘要]。
     * 简报每 15 分钟刷新一次，若不复用，同一批头条一天会被反复重写 90 多次、烧穿日配额；
     * 报道数变化（说明有新增报道）时才重新生成。
     */
    private final Map<Long, String[]> summaryCache = new ConcurrentHashMap<>();
    private static final int SUMMARY_CACHE_LIMIT = 800;

    /** 单次简报生成的 LLM 摘要预算：只升级头条，避免预算消耗在低分事件上 */
    private static final int LLM_SUMMARY_BUDGET = 10;

    public BriefingService(NewsItemRepository newsItemRepository,
                           NewsEventRepository eventRepository,
                           DailyBriefingRepository briefingRepository,
                           ObjectMapper objectMapper,
                           TextRankService textRankService,
                           LLMService llmService,
                           PlatformTransactionManager txManager) {
        this.newsItemRepository = newsItemRepository;
        this.eventRepository = eventRepository;
        this.briefingRepository = briefingRepository;
        this.objectMapper = objectMapper;
        this.textRankService = textRankService;
        this.llmService = llmService;
        this.txTemplate = new TransactionTemplate(txManager);
    }

    /**
     * 取指定日期的简报；date 为空时取「最近有数据的一天」。
     * 命中未过期的快照直接返回，否则重算并落库。
     */
    public BriefingDTO get(String dateParam) {
        LocalDate date = resolveDate(dateParam);
        // 事务内只做查询/组装/落库（毫秒级）；LLM 摘要升级放到事务外，
        // 否则 10 条头条 × 最长 60s 会让一个事务占着数据库连接好几分钟。
        BuildResult built = txTemplate.execute(status -> loadOrBuild(date));
        return applyLlmSummaries(built);
    }

    /** 事务内部分：命中快照直接返回，否则重算并落库 */
    private BuildResult loadOrBuild(LocalDate date) {
        Optional<DailyBriefing> snapshot = briefingRepository.findByBriefDate(date);
        BriefingDTO previous = null;
        if (snapshot.isPresent()) {
            DailyBriefing saved = snapshot.get();
            // 刷新基准是「最新数据日」而不是日历日：凌晨 0 点后数据往往还停在昨天，
            // 若按日历日判断，最新简报会永远走冻结快照；而新一天的数据一旦落库，
            // 旧日期自然变成历史快照，无需再特判。
            LocalDate latestDataDate = toLocalDate(newsItemRepository.findLatestPublishedDate());
            // generatedAt 理论上非空，但历史数据可能为 null（null 视为需要刷新）
            boolean refreshDue = date.equals(latestDataDate)
                    && Optional.ofNullable(saved.getGeneratedAt())
                            .orElse(LocalDateTime.MIN)
                            .isBefore(LocalDateTime.now(ZONE).minusMinutes(TODAY_REFRESH_MINUTES));
            previous = deserialize(saved);
            if (!refreshDue && previous != null) return BuildResult.cached(previous, date);
        }

        BuildResult built = buildWithMeta(date, LocalDate.now(ZONE));
        // 同一事件沿用上一版 LLM 摘要：刷新时先落库的 dto 用的是原始摘要，
        // 若直接覆盖快照，后台升级完成前（约 10 秒/条）所有请求都会退回原始摘要。
        inheritHighlightSummaries(previous, built.dto());
        persist(date, built.dto());
        return built;
    }

    /** 事件未变时沿用上一版 LLM 摘要，避免刷新窗口期摘要退回原文 */
    private static void inheritHighlightSummaries(BriefingDTO previous, BriefingDTO current) {
        if (previous == null || previous.getHighlights() == null || current.getHighlights() == null) return;
        java.util.Map<Long, String> prev = new java.util.HashMap<>();
        for (BriefingHighlightDTO h : previous.getHighlights()) {
            if (h.getEventId() != null && h.getSummary() != null && !h.getSummary().isBlank()) {
                prev.put(h.getEventId(), h.getSummary());
            }
        }
        if (prev.isEmpty()) return;
        for (BriefingHighlightDTO h : current.getHighlights()) {
            String kept = prev.get(h.getEventId());
            if (kept != null) h.setSummary(kept);
        }
    }

    /**
     * 事务外：头条摘要升级改为后台单线程异步执行。
     * 本次请求立即返回（摘要为 TextRank/标题拼接的原值），升级完成后回写快照，
     * 后续请求即可拿到 LLM 版本——避免每 15 分钟刷新时把接口阻塞一分多钟。
     */
    private BriefingDTO applyLlmSummaries(BuildResult built) {
        if (built == null) return null;
        if (!built.upgradePending() || !llmService.available()) return built.dto();
        if (!upgradeRunning.compareAndSet(false, true)) return built.dto();
        llmUpgradePool.submit(() -> {
            try {
                upgradeHighlightSummaries(built.dto().getHighlights(), built.titleById(), built.summaryById());
                txTemplate.executeWithoutResult(status -> persist(built.date(), built.dto()));
                log.info("BRIEFING: 头条摘要 LLM 升级完成 {}（后台任务）", built.date());
            } catch (Exception e) {
                log.warn("BRIEFING: 头条摘要 LLM 升级失败 {} - {}", built.date(), e.getMessage());
            } finally {
                upgradeRunning.set(false);
            }
        });
        return built.dto();
    }

    /** 有数据的最近若干天，供前端日期切换 */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> recentDates(int limit) {
        int max = Math.max(1, Math.min(limit, 60));
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object[] row : newsItemRepository.findRecentPublishedDates(max)) {
            LocalDate d = toLocalDate(row[0]);
            if (d == null) continue;
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", d.format(DATE_FMT));
            item.put("count", ((Number) row[1]).intValue());
            result.add(item);
        }
        return result;
    }

    /** 强制重算（管理员用）：删掉旧快照后重建并落库（与 WeeklyService.regenerate 行为一致） */
    public BriefingDTO regenerate(String dateParam) {
        LocalDate date = resolveDate(dateParam);
        BuildResult built = txTemplate.execute(status -> {
            briefingRepository.findByBriefDate(date).ifPresent(briefingRepository::delete);
            BuildResult b = buildWithMeta(date, LocalDate.now(ZONE));
            persist(date, b.dto());
            return b;
        });
        return applyLlmSummaries(built);
    }

    /**
     * 每天 07:00 预生成当天简报，用户早上打开即可秒开。
     * 生成失败不影响其它任务。
     */
    @Scheduled(cron = "0 0 7 * * *")
    public void warmUpToday() {
        try {
            get(LocalDate.now(ZONE).format(DATE_FMT));
            log.info("每日简报预生成完成：{}", LocalDate.now(ZONE));
        } catch (Exception e) {
            log.warn("每日简报预生成失败：{}", e.getMessage());
        }
    }

    // ==================== 构建 ====================

    /** 构建简报内容（兼容入口；LLM 升级由调用方在事务外单独触发） */
    protected BriefingDTO build(LocalDate date, LocalDate today) {
        return buildWithMeta(date, today).dto();
    }

    /**
     * 构建结果：除 DTO 外带上头条摘要升级所需的标题/摘要映射。
     * upgradePending 表示是否需要调用 LLM（事务提交后再做，避免长事务）。
     */
    private record BuildResult(BriefingDTO dto, LocalDate date,
                               Map<Long, String> titleById, Map<Long, String> summaryById,
                               boolean upgradePending) {
        static BuildResult cached(BriefingDTO dto, LocalDate date) {
            return new BuildResult(dto, date, Map.of(), Map.of(), false);
        }
    }

    /** 构建简报内容（由本类内部的 get/regenerate 在事务内调用） */
    private BuildResult buildWithMeta(LocalDate date, LocalDate today) {
        LocalDateTime start = date.atStartOfDay();
        LocalDateTime end = start.plusDays(1);

        BriefingDTO dto = new BriefingDTO();
        dto.setDate(date.format(DATE_FMT));
        dto.setFrozen(date.isBefore(today));
        dto.setGeneratedAt(LocalDateTime.now(ZONE).format(TIME_FMT));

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
            candidates.add(toHighlight(event, todayReports, isNew, newsIdsByEvent.get(event.getId()),
                    lastSeenMap.get(event.getId()), date, titleById, summaryById));
        }

        candidates.sort(Comparator.comparingDouble(BriefingHighlightDTO::getScore).reversed());

        dto.setHighlights(pickHighlights(candidates));
        dto.setSections(buildSections(candidates, dto.getHighlights()));
        dto.setCountries(countries.size() > 8 ? new ArrayList<>(countries.subList(0, 8)) : countries);

        stats.setEventCount(candidates.size());
        stats.setNewEventCount(newEventCount);
        stats.setUpdatedEventCount(candidates.size() - newEventCount);
        dto.setStats(stats);
        dto.setSignals(buildSignals(stats, countries, candidates));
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

    private BriefingHighlightDTO toHighlight(NewsEvent event, int todayReports, boolean isNew,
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
        dto.setLastSeen(lastSeen != null ? lastSeen.format(TIME_FMT) : null);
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
        dto.setScore(score(dto, isNew));
        dto.setReasons(explain(dto, isNew));
        return dto;
    }

    /**
     * 头条摘要 LLM 升级：对选中的头条（按分数顺序，预算内）用 LLM 把多条报道
     * 提炼成 2 句事件级摘要；LLM 不可用/失败时保留原摘要（TextRank/标题拼接），零降级风险。
     */
    private void upgradeHighlightSummaries(List<BriefingHighlightDTO> highlights,
                                           Map<Long, String> titleById, Map<Long, String> summaryById) {
        if (highlights == null || highlights.isEmpty() || !llmService.available()) return;
        int budget = LLM_SUMMARY_BUDGET;
        for (BriefingHighlightDTO dto : highlights) {
            List<Long> newsIds = dto.getNewsIds();
            if (newsIds == null || newsIds.size() < 2) continue;

            // 报道数没变就复用上次结果，不重复调用 LLM
            String signature = String.valueOf(newsIds.size());
            String[] cached = summaryCache.get(dto.getEventId());
            if (cached != null && signature.equals(cached[0])) {
                dto.setSummary(cached[1]);
                continue;
            }
            if (budget <= 0) break;

            List<String> titles = new ArrayList<>();
            List<String> summaries = new ArrayList<>();
            for (Long id : newsIds) {
                titles.add(titleById.getOrDefault(id, ""));
                summaries.add(summaryById.get(id));
            }
            String llmSummary = llmService.eventSummary(dto.getTitle(), titles, summaries);
            if (llmSummary != null && !llmSummary.isBlank()) {
                dto.setSummary(llmSummary);
                budget--;
                if (summaryCache.size() > SUMMARY_CACHE_LIMIT) summaryCache.clear();
                summaryCache.put(dto.getEventId(), new String[]{signature, llmSummary});
                log.debug("BRIEFING: 头条摘要 LLM 升级 eventId={} - {}", dto.getEventId(),
                        llmSummary.substring(0, Math.min(40, llmSummary.length())));
            }
        }
    }

    /**
     * 一句话摘要：
     *  - 事件有 ≥2 条真实摘要 → TextRank 抽取 2 句生成「事件级摘要」（多条报道的全貌）；
     *  - 只有 1 条真实摘要 → 直接用（截 120 字）；
     *  - 没有真实摘要 → 退回「当日最新 3 条标题拼接」；
     *  - 只有 1 条报道且没有真实摘要时，标题本身就是摘要，返回 null 不重复展示。
     */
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

    private List<String> buildSignals(BriefingDTO.Stats stats,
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

    // ==================== 快照读写 ====================

    private void persist(LocalDate date, BriefingDTO dto) {
        try {
            DailyBriefing entity = briefingRepository.findByBriefDate(date).orElseGet(DailyBriefing::new);
            entity.setBriefDate(date);
            entity.setPayload(objectMapper.writeValueAsString(dto));
            entity.setGeneratedAt(LocalDateTime.now(ZONE));
            entity.setNewsCount(dto.getStats() != null ? dto.getStats().getNewsCount() : 0);
            entity.setEventCount(dto.getStats() != null ? dto.getStats().getEventCount() : 0);
            briefingRepository.save(entity);
        } catch (Exception e) {
            // 快照只是加速与冻结手段，写失败不影响本次返回
            log.warn("保存每日简报快照失败 {}：{}", date, e.getMessage());
        }
    }

    private BriefingDTO deserialize(DailyBriefing saved) {
        try {
            return objectMapper.readValue(saved.getPayload(), BriefingDTO.class);
        } catch (Exception e) {
            log.warn("简报快照反序列化失败，将重算 {}：{}", saved.getBriefDate(), e.getMessage());
            return null;
        }
    }

    // ==================== 工具 ====================

    private LocalDate resolveDate(String dateParam) {
        if (dateParam != null && !dateParam.isBlank()) {
            try {
                return LocalDate.parse(dateParam.trim(), DATE_FMT);
            } catch (Exception e) {
                log.debug("非法日期参数 {}，回退到最新日期", dateParam);
            }
        }
        LocalDate latest = toLocalDate(newsItemRepository.findLatestPublishedDate());
        return latest != null ? latest : LocalDate.now(ZONE);
    }

    private LocalDate toLocalDate(Object value) {
        if (value == null) return null;
        if (value instanceof LocalDate ld) return ld;
        if (value instanceof java.sql.Date sd) return sd.toLocalDate();
        if (value instanceof java.util.Date d) return d.toInstant().atZone(ZONE).toLocalDate();
        try {
            return LocalDate.parse(value.toString().substring(0, 10));
        } catch (Exception e) {
            return null;
        }
    }
}
