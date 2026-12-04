package com.mohong.newsmap.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mohong.newsmap.dto.WeeklyDTO;
import com.mohong.newsmap.entity.NewsEvent;
import com.mohong.newsmap.entity.WeeklyBriefing;
import com.mohong.newsmap.repository.NewsEventRepository;
import com.mohong.newsmap.repository.NewsItemRepository;
import com.mohong.newsmap.repository.WeeklyBriefingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

/**
 * 周报：回答「这周世界上发生了什么」。
 *
 * 报告周期固定为周一 ~ 周日。取数规则与每日简报一致：
 * 周期结束后快照冻结；进行中的周期（含跨周期边界的最新数据）定期刷新。
 * 环比对照上一个自然周，让「这周比上周多/少了什么」一眼可见。
 */
@Service
public class WeeklyService {

    private static final Logger log = LoggerFactory.getLogger(WeeklyService.class);

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** 进行中周期的快照刷新间隔（分钟） */
    private static final long ACTIVE_REFRESH_MINUTES = 60;
    /** Top 事件条数 */
    private static final int TOP_EVENT_LIMIT = 10;
    /** 区域热度条数 */
    private static final int TOP_COUNTRY_LIMIT = 10;

    private static final Map<String, String> TAG_LABELS = Map.ofEntries(
            Map.entry("TECH", "科技"), Map.entry("ECONOMY", "经济"), Map.entry("ENERGY", "能源"),
            Map.entry("POLITICS", "政治"), Map.entry("HEALTH", "卫生"), Map.entry("DEFENSE", "防务"),
            Map.entry("DISASTER", "灾害"), Map.entry("JUSTICE", "司法"),
            Map.entry("SPORTS", "体育"), Map.entry("ENTERTAINMENT", "娱乐"), Map.entry("GENERAL", "综合"));

    private final NewsItemRepository newsItemRepository;
    private final NewsEventRepository eventRepository;
    private final WeeklyBriefingRepository weeklyRepository;
    private final ObjectMapper objectMapper;
    private final LLMService llmService;
    private final TransactionTemplate txTemplate;

    /**
     * 周报综述专用单线程池。LLM 单次实测 45s 上下，不能放在请求线程里等，
     * 也不能放在数据库事务里（否则一个事务占着连接近一分钟）。
     */
    private final ExecutorService narrativePool = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "weekly-narrative");
        t.setDaemon(true);
        return t;
    });
    /** 同一时刻只跑一个综述任务，避免并发请求重复烧配额 */
    private final AtomicBoolean narrativeRunning = new AtomicBoolean(false);
    /**
     * 综述缓存：key=周起始日，value=[数据签名, 综述文本]。
     * 进行中周期每 60 分钟刷新一次，若不复用，同一周会反复重写 20 多次；
     * 报道数变化（说明有新数据）时才重新生成。
     */
    private final Map<LocalDate, String[]> narrativeCache = new ConcurrentHashMap<>();

    public WeeklyService(NewsItemRepository newsItemRepository,
                         NewsEventRepository eventRepository,
                         WeeklyBriefingRepository weeklyRepository,
                         ObjectMapper objectMapper,
                         LLMService llmService,
                         PlatformTransactionManager txManager) {
        this.newsItemRepository = newsItemRepository;
        this.eventRepository = eventRepository;
        this.weeklyRepository = weeklyRepository;
        this.objectMapper = objectMapper;
        this.llmService = llmService;
        this.txTemplate = new TransactionTemplate(txManager);
    }

    /** 构建结果：DTO + 该周起始日 + 是否需要补生成 LLM 综述 */
    private record BuildResult(WeeklyDTO dto, LocalDate weekStart, boolean narrativePending) {}

    /**
     * 取周报。weekStart 为空时取「最新数据所在周」。
     * 周期已结束 → 冻结快照直接返回；进行中 → 每 60 分钟刷新一次。
     */
    public WeeklyDTO get(String weekStartParam) {
        LocalDate latestDataDate = toLocalDate(newsItemRepository.findLatestPublishedDate());
        if (latestDataDate == null) {
            return emptyDto(null);
        }

        LocalDate weekStart = parseWeekStart(weekStartParam, latestDataDate);
        LocalDate weekEnd = weekStart.plusDays(6);
        boolean frozen = weekEnd.isBefore(latestDataDate);

        // 事务内只做查询/组装/落库（毫秒级）；LLM 综述放到事务外的后台线程，
        // 否则请求线程要干等 45s，事务还会一直占着数据库连接。
        BuildResult built = txTemplate.execute(status -> loadOrBuild(weekStart, weekEnd, latestDataDate, frozen));
        scheduleNarrative(built);
        return built == null ? emptyDto(weekStart) : built.dto();
    }

    /** 事务内部分：命中快照直接用，否则重算并落库 */
    private BuildResult loadOrBuild(LocalDate weekStart, LocalDate weekEnd,
                                    LocalDate latestDataDate, boolean frozen) {
        Optional<WeeklyBriefing> snapshot = weeklyRepository.findByWeekStart(weekStart);
        WeeklyDTO previous = null;
        if (snapshot.isPresent()) {
            WeeklyBriefing saved = snapshot.get();
            // generatedAt 理论上非空，但历史数据可能为 null（null 视为需要刷新）
            boolean refreshDue = !frozen && Optional
                    .ofNullable(saved.getGeneratedAt())
                    .orElse(LocalDateTime.MIN)
                    .isBefore(LocalDateTime.now(ZONE).minusMinutes(ACTIVE_REFRESH_MINUTES));
            previous = deserialize(saved);
            if (!refreshDue && previous != null) {
                return new BuildResult(previous, weekStart, false);
            }
        }

        WeeklyDTO dto = build(weekStart, weekEnd, latestDataDate);
        if (!dto.isEmpty()) {
            // 数据未变就沿用上一版综述：否则每次刷新都会先用「无综述」版本覆盖快照，
            // 要等后台 LLM（约 45 秒）回来才补上，这段时间所有请求都看不到综述；
            // 万一后台生成失败，综述会一直缺失到下一次刷新。
            if (previous != null && previous.getNarrative() != null && !previous.getNarrative().isBlank()
                    && signatureOf(previous).equals(signatureOf(dto))) {
                dto.setNarrative(previous.getNarrative());
            }
            persist(weekStart, dto);
        }
        boolean pending = !dto.isEmpty() && (dto.getNarrative() == null || dto.getNarrative().isBlank());
        return new BuildResult(dto, weekStart, pending);
    }

    /**
     * 事务外的后台综述生成：命中缓存直接回填，否则异步调用 LLM，
     * 完成后在短事务里回写快照，后续请求即可拿到综述全文。
     */
    private void scheduleNarrative(BuildResult built) {
        if (built == null || built.dto().isEmpty() || !built.narrativePending()) return;
        WeeklyDTO dto = built.dto();
        if (!llmService.available()) return;

        String signature = signatureOf(dto);
        String[] cached = narrativeCache.get(built.weekStart());
        if (cached != null && signature.equals(cached[0])) {
            dto.setNarrative(cached[1]);
            return;
        }
        if (!narrativeRunning.compareAndSet(false, true)) return;

        narrativePool.submit(() -> {
            try {
                String narrative = buildNarrative(dto);
                if (narrative != null && !narrative.isBlank()) {
                    dto.setNarrative(narrative);
                    if (narrativeCache.size() > 200) narrativeCache.clear();
                    narrativeCache.put(built.weekStart(), new String[]{signature, narrative});
                    txTemplate.executeWithoutResult(status -> persist(built.weekStart(), dto));
                    log.info("WEEKLY: 综述已回写快照 {}", built.weekStart());
                }
            } catch (Exception e) {
                log.warn("WEEKLY: 后台综述生成失败 {} - {}", built.weekStart(), e.getMessage());
            } finally {
                narrativeRunning.set(false);
            }
        });
    }

    /** 数据签名：报道数 + Top 事件数变化即视为需要重算综述 */
    private static String signatureOf(WeeklyDTO dto) {
        int news = dto.getStats() == null ? 0 : dto.getStats().getNewsCount();
        int top = dto.getTopEvents() == null ? 0 : dto.getTopEvents().size();
        return news + "/" + top;
    }

    /** 可选的报告周期列表（供前端周期切换） */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> availableWeeks() {
        List<Map<String, Object>> result = new ArrayList<>();
        for (WeeklyBriefing w : weeklyRepository.findTop20ByOrderByWeekStartDesc()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("weekStart", w.getWeekStart().format(DATE_FMT));
            item.put("generatedAt", w.getGeneratedAt().format(TIME_FMT));
            result.add(item);
        }
        return result;
    }

    /** 每周一 08:00 预生成上一周的完整周报 */
    @Scheduled(cron = "0 0 8 * * MON", zone = "Asia/Shanghai")
    public void scheduledBuild() {
        LocalDate lastWeekStart = LocalDate.now(ZONE).minusWeeks(1)
                .with(DayOfWeek.MONDAY);
        try {
            LocalDate latestDataDate = toLocalDate(newsItemRepository.findLatestPublishedDate());
            if (latestDataDate == null) return;
            WeeklyDTO dto = build(lastWeekStart, lastWeekStart.plusDays(6), latestDataDate);
            if (!dto.isEmpty()) {
                // 定时任务在后台线程，同步生成综述即可（不阻塞任何用户请求）
                String narrative = buildNarrative(dto);
                if (narrative != null && !narrative.isBlank()) dto.setNarrative(narrative);
                persist(lastWeekStart, dto);
                log.info("WEEKLY: 预生成周报 {}（综述 {}）", lastWeekStart, narrative == null ? "无" : "已生成");
            }
        } catch (Exception e) {
            log.warn("WEEKLY: 预生成周报 {} 失败: {}", lastWeekStart, e.getMessage());
        }
    }

    /** 强制重算（管理员用）；weekStart 与 get() 同源归一化，避免产生非周一 key 的重复快照 */
    public WeeklyDTO regenerate(String weekStartParam) {
        LocalDate latestDataDate = toLocalDate(newsItemRepository.findLatestPublishedDate());
        if (latestDataDate == null) return emptyDto(null);
        LocalDate weekStart = parseWeekStart(weekStartParam, latestDataDate);
        BuildResult built = txTemplate.execute(status -> {
            WeeklyDTO dto = build(weekStart, weekStart.plusDays(6), latestDataDate);
            if (!dto.isEmpty()) persist(weekStart, dto);
            boolean pending = !dto.isEmpty() && (dto.getNarrative() == null || dto.getNarrative().isBlank());
            return new BuildResult(dto, weekStart, pending);
        });
        scheduleNarrative(built);
        return built == null ? emptyDto(weekStart) : built.dto();
    }

    /** 解析并归一化 weekStart 参数到周一；非法值回退 latestDataDate 所在周 */
    private LocalDate parseWeekStart(String weekStartParam, LocalDate latestDataDate) {
        if (weekStartParam == null || weekStartParam.isBlank()) {
            return mondayOf(latestDataDate);
        }
        try {
            return mondayOf(LocalDate.parse(weekStartParam));
        } catch (DateTimeParseException e) {
            log.warn("WEEKLY: 非法 weekStart 参数「{}」，回退到最新数据周", weekStartParam);
            return mondayOf(latestDataDate);
        }
    }

    // ==================== 构建逻辑 ====================

    private WeeklyDTO build(LocalDate weekStart, LocalDate weekEnd, LocalDate latestDataDate) {
        LocalDateTime start = weekStart.atStartOfDay(ZONE).toLocalDateTime();
        LocalDateTime end = weekEnd.plusDays(1).atStartOfDay(ZONE).toLocalDateTime();

        // 该周期内是否有数据；完全无数据返回空报告（不落库，避免污染周期列表）
        if (newsItemRepository.countActiveByDateRange(start, end) == 0) {
            return emptyDto(weekStart);
        }

        WeeklyDTO dto = new WeeklyDTO();
        dto.setWeekStart(weekStart.format(DATE_FMT));
        dto.setWeekEnd(weekEnd.format(DATE_FMT));
        dto.setGeneratedAt(LocalDateTime.now(ZONE).format(TIME_FMT));
        dto.setFrozen(weekEnd.isBefore(latestDataDate));
        dto.setEmpty(false);

        // ---- 本周核心数字 ----
        WeeklyDTO.Stats stats = new WeeklyDTO.Stats();
        long newsCount = newsItemRepository.countActiveByDateRange(start, end);
        stats.setNewsCount((int) newsCount);
        stats.setCritCount(countSeverity(start, end, "CRIT"));
        stats.setWarnCount(countSeverity(start, end, "WARN"));

        List<Object[]> eventAgg = newsItemRepository.aggregateEventByRange(start, end);
        stats.setEventCount(eventAgg.size());

        // 新起事件：firstSeen 落在本周期内（不要求仍然 ACTIVE，周初新起后可能已被关闭）
        stats.setNewEventCount((int) eventRepository.countByFirstSeenRange(start, end));

        List<Object[]> countryAgg = newsItemRepository.countCountryByRange(start, end);
        stats.setCountryCount(countryAgg.size());

        // ---- 上周环比 ----
        LocalDateTime prevStart = start.minusDays(7);
        LocalDateTime prevEnd = end.minusDays(7);
        stats.setPrevNewsCount((int) newsItemRepository.countActiveByDateRange(prevStart, prevEnd));
        stats.setPrevCritCount(countSeverity(prevStart, prevEnd, "CRIT"));
        dto.setStats(stats);

        // ---- 7 天趋势 ----
        List<WeeklyDTO.DayPoint> trend = new ArrayList<>();
        Map<LocalDate, Integer> byDay = new HashMap<>();
        for (Object[] row : newsItemRepository.countByDateRange(start, end)) {
            LocalDate d = toLocalDate(row[0]);
            if (d != null) byDay.merge(d, ((Number) row[2]).intValue(), Integer::sum);
        }
        for (int i = 0; i < 7; i++) {
            LocalDate d = weekStart.plusDays(i);
            trend.add(new WeeklyDTO.DayPoint(d.format(DATE_FMT), byDay.getOrDefault(d, 0)));
        }
        dto.setDailyTrend(trend);

        // ---- 主题分布 ----
        Map<String, Integer> tagCounts = new HashMap<>();
        for (Object[] row : newsItemRepository.countByDateRange(start, end)) {
            String tag = String.valueOf(row[1]);
            tagCounts.merge(tag, ((Number) row[2]).intValue(), Integer::sum);
        }
        dto.setTagDistribution(tagCounts.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .map(e -> new WeeklyDTO.TagCount(e.getKey(),
                        TAG_LABELS.getOrDefault(e.getKey(), e.getKey()), e.getValue()))
                .toList());

        // ---- Top 事件（按本周报道数排序）----
        List<WeeklyDTO.TopEvent> topEvents = new ArrayList<>();
        Map<Long, Object[]> aggById = eventAgg.stream()
                .collect(Collectors.toMap(r -> ((Number) r[0]).longValue(), r -> r, (a, b) -> a));
        if (!aggById.isEmpty()) {
            Map<Long, NewsEvent> events = eventRepository
                    .findAllWithCountryByIds(aggById.keySet()).stream()
                    .collect(Collectors.toMap(NewsEvent::getId, e -> e));
            aggById.entrySet().stream()
                    .sorted((a, b) -> Integer.compare(
                            ((Number) b.getValue()[1]).intValue(),
                            ((Number) a.getValue()[1]).intValue()))
                    .limit(TOP_EVENT_LIMIT)
                    .forEach(entry -> {
                        NewsEvent e = events.get(entry.getKey());
                        if (e == null) return;
                        Object[] agg = entry.getValue();
                        WeeklyDTO.TopEvent te = new WeeklyDTO.TopEvent();
                        te.setEventId(e.getId());
                        // 事件内最新报道的 news id：前端点击卡片跳详情用
                        te.setLatestNewsId(newsItemRepository.findActiveIdsByEvent(
                                e.getId(), org.springframework.data.domain.PageRequest.of(0, 1))
                                .stream().findFirst().orElse(null));
                        te.setTitle(e.getLatestTitle());
                        te.setTag(e.getTag());
                        te.setSeverity(e.getSeverity());
                        te.setCountryName(e.getCountry() == null ? "" : e.getCountry().getNameCn());
                        te.setNewsCount(((Number) agg[1]).intValue());
                        te.setDays(e.getFirstSeen() == null || e.getLastSeen() == null ? 0
                                : (int) Math.max(1, ChronoUnit.DAYS.between(
                                        e.getFirstSeen().toLocalDate(), e.getLastSeen().toLocalDate()) + 1));
                        te.setLastSeen(e.getLastSeen() == null ? "" : e.getLastSeen().format(TIME_FMT));
                        topEvents.add(te);
                    });
        }
        dto.setTopEvents(topEvents);

        // ---- 区域热度（含上周对照）----
        Map<String, Integer> prevByCountry = new HashMap<>();
        for (Object[] row : newsItemRepository.countCountryByRange(prevStart, prevEnd)) {
            prevByCountry.put(String.valueOf(row[0]), ((Number) row[2]).intValue());
        }
        dto.setTopCountries(countryAgg.stream()
                .limit(TOP_COUNTRY_LIMIT)
                .map(row -> new WeeklyDTO.CountryCount(
                        String.valueOf(row[0]), String.valueOf(row[1]),
                        ((Number) row[2]).intValue(),
                        prevByCountry.getOrDefault(String.valueOf(row[0]), 0)))
                .toList());

        // ---- 一句话信号（依赖 stats/tagDistribution/topCountries，放在最后）----
        dto.setSignals(buildSignals(dto, countryAgg, eventAgg.size()));

        // ---- LLM 综述由调用方在事务外生成（避免请求线程干等 + 长事务）----
        return dto;
    }

    /**
     * LLM 周报叙述：把统计数字与 Top 事件交给 LLM 写 2~3 段综述。
     * 每周只跑一两次（定时+手动），成本可忽略；LLM 不可用时返回 null，
     * 前端退回展示 signals 列表，行为与升级前一致。
     */
    private String buildNarrative(WeeklyDTO dto) {
        if (!llmService.available()) return null;
        try {
            Map<String, Object> stats = new LinkedHashMap<>();
            WeeklyDTO.Stats s = dto.getStats();
            stats.put("报道总数", s.getNewsCount());
            stats.put("推进事件数", s.getEventCount());
            stats.put("新起事件数", s.getNewEventCount());
            stats.put("危急事件数", s.getCritCount());
            stats.put("涉及国家数", s.getCountryCount());
            if (s.getPrevNewsCount() > 0) {
                stats.put("上周报道数", s.getPrevNewsCount());
            }
            List<String> topLines = new ArrayList<>();
            for (WeeklyDTO.TopEvent te : dto.getTopEvents()) {
                topLines.add(String.format("[%s/%s] %s（%d 条报道，追踪 %d 天）",
                        te.getCountryName(), te.getTag(), te.getTitle(), te.getNewsCount(), te.getDays()));
            }
            String narrative = llmService.weeklyNarrative(
                    dto.getWeekStart() + " ~ " + dto.getWeekEnd(), stats, topLines);
            if (narrative != null) {
                log.info("WEEKLY: LLM 综述生成完成（{} 字）", narrative.length());
            }
            return narrative;
        } catch (Exception e) {
            log.warn("WEEKLY: LLM 综述生成失败（不影响周报）- {}", e.getMessage());
            return null;
        }
    }

    private List<String> buildSignals(WeeklyDTO dto, List<Object[]> countryAgg, int eventCount) {
        List<String> signals = new ArrayList<>();
        WeeklyDTO.Stats s = dto.getStats();
        if (s.getPrevNewsCount() > 0) {
            long diff = s.getNewsCount() - s.getPrevNewsCount();
            String pct = String.format("%+.0f%%", diff * 100.0 / s.getPrevNewsCount());
            signals.add(String.format("本周共 %d 条报道，较上周 %s（上周 %d 条）",
                    s.getNewsCount(), diff >= 0 ? "增加 " + pct : "减少 " + pct.replace("+", ""), s.getPrevNewsCount()));
        } else {
            signals.add(String.format("本周共 %d 条报道（上周无数据）", s.getNewsCount()));
        }
        signals.add(String.format("%d 起事件有进展，其中 %d 起为本周新起", eventCount, s.getNewEventCount()));
        if (!countryAgg.isEmpty()) {
            signals.add(String.format("热度最高国家：%s（%d 条）", countryAgg.get(0)[1], ((Number) countryAgg.get(0)[2]).intValue()));
        }
        if (!dto.getTagDistribution().isEmpty()) {
            WeeklyDTO.TagCount top = dto.getTagDistribution().get(0);
            signals.add(String.format("最活跃主题：%s（%d 条，占 %.0f%%）",
                    top.getLabel(), top.getCount(), top.getCount() * 100.0 / Math.max(s.getNewsCount(), 1)));
        }
        return signals;
    }

    // ==================== 快照读写 ====================

    private void persist(LocalDate weekStart, WeeklyDTO dto) {
        try {
            WeeklyBriefing entity = weeklyRepository.findByWeekStart(weekStart)
                    .orElseGet(() -> {
                        WeeklyBriefing w = new WeeklyBriefing();
                        w.setWeekStart(weekStart);
                        return w;
                    });
            entity.setPayload(objectMapper.writeValueAsString(dto));
            entity.setGeneratedAt(LocalDateTime.now(ZONE));
            weeklyRepository.save(entity);
        } catch (Exception e) {
            // 快照写失败不影响本次返回
            log.warn("WEEKLY: 快照写入失败 {}: {}", weekStart, e.getMessage());
        }
    }

    private WeeklyDTO deserialize(WeeklyBriefing entity) {
        try {
            return objectMapper.readValue(entity.getPayload(), WeeklyDTO.class);
        } catch (Exception e) {
            log.warn("WEEKLY: 快照读取失败，重算: {}", e.getMessage());
            return null;
        }
    }

    private WeeklyDTO emptyDto(LocalDate weekStart) {
        WeeklyDTO dto = new WeeklyDTO();
        if (weekStart != null) {
            dto.setWeekStart(weekStart.format(DATE_FMT));
            dto.setWeekEnd(weekStart.plusDays(6).format(DATE_FMT));
        }
        dto.setEmpty(true);
        dto.setGeneratedAt(LocalDateTime.now(ZONE).format(TIME_FMT));
        return dto;
    }

    private int countSeverity(LocalDateTime start, LocalDateTime end, String severity) {
        return newsItemRepository.countSeverityByRange(start, end).stream()
                .filter(row -> severity.equals(String.valueOf(row[0])))
                .mapToInt(row -> ((Number) row[1]).intValue())
                .sum();
    }

    private static LocalDate mondayOf(LocalDate date) {
        return date.with(DayOfWeek.MONDAY);
    }

    private static LocalDate toLocalDate(Object o) {
        if (o == null) return null;
        if (o instanceof LocalDate d) return d;
        if (o instanceof LocalDateTime dt) return dt.toLocalDate();
        if (o instanceof java.sql.Date d) return d.toLocalDate();
        if (o instanceof java.sql.Timestamp ts) return ts.toLocalDateTime().toLocalDate();
        return null;
    }
}
