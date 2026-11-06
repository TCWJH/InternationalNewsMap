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
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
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

    public WeeklyService(NewsItemRepository newsItemRepository,
                         NewsEventRepository eventRepository,
                         WeeklyBriefingRepository weeklyRepository,
                         ObjectMapper objectMapper) {
        this.newsItemRepository = newsItemRepository;
        this.eventRepository = eventRepository;
        this.weeklyRepository = weeklyRepository;
        this.objectMapper = objectMapper;
    }

    /**
     * 取周报。weekStart 为空时取「最新数据所在周」。
     * 周期已结束 → 冻结快照直接返回；进行中 → 每 60 分钟刷新一次。
     */
    @Transactional
    public WeeklyDTO get(String weekStartParam) {
        LocalDate latestDataDate = toLocalDate(newsItemRepository.findLatestPublishedDate());
        if (latestDataDate == null) {
            return emptyDto(null);
        }

        LocalDate weekStart = parseWeekStart(weekStartParam, latestDataDate);
        LocalDate weekEnd = weekStart.plusDays(6);
        boolean frozen = weekEnd.isBefore(latestDataDate);

        Optional<WeeklyBriefing> snapshot = weeklyRepository.findByWeekStart(weekStart);
        if (snapshot.isPresent()) {
            WeeklyBriefing saved = snapshot.get();
            // generatedAt 理论上非空，但历史数据可能为 null（null 视为需要刷新）
            boolean refreshDue = !frozen && Optional
                    .ofNullable(saved.getGeneratedAt())
                    .orElse(LocalDateTime.MIN)
                    .isBefore(LocalDateTime.now(ZONE).minusMinutes(ACTIVE_REFRESH_MINUTES));
            if (!refreshDue) {
                WeeklyDTO cached = deserialize(saved);
                if (cached != null) return cached;
            }
        }

        WeeklyDTO dto = build(weekStart, weekEnd, latestDataDate);
        persist(weekStart, dto);
        return dto;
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
                persist(lastWeekStart, dto);
                log.info("WEEKLY: 预生成周报 {}", lastWeekStart);
            }
        } catch (Exception e) {
            log.warn("WEEKLY: 预生成周报 {} 失败: {}", lastWeekStart, e.getMessage());
        }
    }

    /** 强制重算（管理员用）；weekStart 与 get() 同源归一化，避免产生非周一 key 的重复快照 */
    @Transactional
    public WeeklyDTO regenerate(String weekStartParam) {
        LocalDate latestDataDate = toLocalDate(newsItemRepository.findLatestPublishedDate());
        if (latestDataDate == null) return emptyDto(null);
        LocalDate weekStart = parseWeekStart(weekStartParam, latestDataDate);
        WeeklyDTO dto = build(weekStart, weekStart.plusDays(6), latestDataDate);
        persist(weekStart, dto);
        return dto;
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

        return dto;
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
