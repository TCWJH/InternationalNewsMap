package com.mohong.newsmap.service;

import com.mohong.newsmap.dto.CountryCorrelationDTO;
import com.mohong.newsmap.dto.NewsItemDTO;
import com.mohong.newsmap.dto.NewsStatisticsDTO;
import com.mohong.newsmap.dto.NewsTrendDTO;
import com.mohong.newsmap.entity.Country;
import com.mohong.newsmap.entity.NewsItem;
import com.mohong.newsmap.repository.CountryRepository;
import com.mohong.newsmap.repository.NewsItemRepository;
import com.mohong.newsmap.util.ContinentInference;

import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 新闻统计与图分析：统计分布、趋势聚合、国家共现关联、历史回放。
 *
 * 与 {@link NewsQueryService} 分开，是因为这些方法各自有独立的聚合/补全逻辑
 * （日期补全、共现矩阵、Top N 排序），混在列表查询里会让单个类重新膨胀。
 *
 * 只读实现，事务注解保留在 {@link NewsService} 门面方法上。
 */
public class NewsAnalyticsService {

    private final NewsItemRepository newsItemRepository;
    private final CountryRepository countryRepository;
    private final NewsDtoMapper mapper;

    public NewsAnalyticsService(NewsItemRepository newsItemRepository,
                                CountryRepository countryRepository,
                                NewsDtoMapper mapper) {
        this.newsItemRepository = newsItemRepository;
        this.countryRepository = countryRepository;
        this.mapper = mapper;
    }

    public NewsStatisticsDTO getNewsStatistics() {
        List<NewsItem> allActive = newsItemRepository.findAllActive();
        List<NewsItem> all = newsItemRepository.findAll();

        NewsStatisticsDTO stats = new NewsStatisticsDTO();
        stats.setTotalNews(all.size());
        stats.setActiveNews(allActive.size());

        // 标签分布（10 主题类 + GENERAL 兜底，与 NewsFetchService.TAG_KEYWORDS 顺序一致）
        Map<String, Integer> tagDist = new LinkedHashMap<>();
        tagDist.put("TECH", 0);
        tagDist.put("ECONOMY", 0);
        tagDist.put("ENERGY", 0);
        tagDist.put("POLITICS", 0);
        tagDist.put("HEALTH", 0);
        tagDist.put("DEFENSE", 0);
        tagDist.put("DISASTER", 0);
        tagDist.put("JUSTICE", 0);
        tagDist.put("SPORTS", 0);
        tagDist.put("ENTERTAINMENT", 0);
        tagDist.put("GENERAL", 0);
        allActive.forEach(n -> tagDist.merge(n.getTag(), 1, Integer::sum));
        stats.setTagDistribution(tagDist);

        // 严重度分布
        Map<String, Integer> sevDist = new LinkedHashMap<>();
        sevDist.put("CRIT", 0);
        sevDist.put("WARN", 0);
        sevDist.put("STBL", 0);
        allActive.forEach(n -> sevDist.merge(n.getSeverity(), 1, Integer::sum));
        stats.setSeverityDistribution(sevDist);

        // 大洲分布
        Map<String, Integer> contDist = new LinkedHashMap<>();
        allActive.forEach(n -> {
            String cont = ContinentInference.continentOf(n.getCountry().getCode());
            contDist.merge(cont, 1, Integer::sum);
        });
        stats.setContinentDistribution(contDist);

        // Top 国家
        Map<String, List<NewsItem>> byCountry = allActive.stream()
                .collect(Collectors.groupingBy(n -> n.getCountry().getCode()));
        List<NewsStatisticsDTO.CountryNewsCount> topCountries = byCountry.entrySet().stream()
                .map(e -> {
                    String nameCn = e.getValue().get(0).getCountry().getNameCn();
                    return new NewsStatisticsDTO.CountryNewsCount(e.getKey(), nameCn, e.getValue().size());
                })
                .sorted((a, b) -> b.getCount().compareTo(a.getCount()))
                .limit(8)
                .collect(Collectors.toList());
        stats.setTopCountries(topCountries);

        return stats;
    }

    /**
     * 获取新闻趋势数据（按日期+标签聚合）。
     * 使用原生SQL做DB层聚合，避免全量加载到内存。
     */
    public NewsTrendDTO getNewsTrends(Integer days, String countryCode) {
        // days 有硬上限：该接口匿名可访问，无上限时单请求可构造百万级循环打死服务
        int safeDays = Math.max(1, Math.min(days != null ? days : 7, 90));
        LocalDateTime endDate = LocalDateTime.now();
        LocalDateTime startDate = endDate.minusDays(safeDays);

        List<Object[]> rows;
        if (countryCode != null && !countryCode.isBlank()) {
            rows = newsItemRepository.countByDateRangeAndCountry(
                    countryCode.toUpperCase(), startDate, endDate);
        } else {
            rows = newsItemRepository.countByDateRange(startDate, endDate);
        }

        // 按 date 分组构建 TrendPoint
        Map<String, NewsTrendDTO.TrendPoint> pointMap = new LinkedHashMap<>();
        for (Object[] row : rows) {
            String dateStr = (row[0] instanceof Date)
                    ? ((Date) row[0]).toLocalDate().toString()
                    : String.valueOf(row[0]);
            String tag = String.valueOf(row[1]);
            int count = ((Number) row[2]).intValue();

            NewsTrendDTO.TrendPoint point = pointMap.computeIfAbsent(
                    dateStr, NewsTrendDTO.TrendPoint::new);
            switch (tag.toUpperCase()) {
                case "TECH"     -> point.setTechCount(count);
                case "ECONOMY"  -> point.setEconomyCount(count);
                case "ENERGY"   -> point.setEnergyCount(count);
                case "POLITICS" -> point.setPoliticsCount(count);
                case "HEALTH"   -> point.setHealthCount(count);
                case "DEFENSE"  -> point.setDefenseCount(count);
                case "DISASTER" -> point.setDisasterCount(count);
                case "JUSTICE"  -> point.setJusticeCount(count);
                case "SPORTS"   -> point.setSportsCount(count);
                case "ENTERTAINMENT" -> point.setEntertainmentCount(count);
                case "GENERAL"  -> point.setGeneralCount(count);
            }
            point.recalcTotal();
        }

        // 补全日期范围内缺失的日期
        LocalDate dStart = startDate.toLocalDate();
        LocalDate dEnd = endDate.toLocalDate();
        for (LocalDate d = dStart; !d.isAfter(dEnd); d = d.plusDays(1)) {
            pointMap.computeIfAbsent(d.toString(), NewsTrendDTO.TrendPoint::new);
        }
        // computeIfAbsent 会把补全日期追加到 map 末尾，必须重排序保证 X 轴时间有序
        List<NewsTrendDTO.TrendPoint> sortedPoints = pointMap.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(Map.Entry::getValue)
                .collect(Collectors.toCollection(ArrayList::new));

        NewsTrendDTO dto = new NewsTrendDTO();
        dto.setTrendPoints(sortedPoints);
        return dto;
    }

    /**
     * 分析国家间新闻共现关系。
     * 同一天出现新闻的国家两两配对，统计共现次数。
     */
    public List<CountryCorrelationDTO> getCountryCorrelations(Integer windowDays) {
        LocalDateTime cutoff = LocalDateTime.now()
                .minusDays(windowDays != null ? windowDays : 30);
        List<NewsItem> recentNews = newsItemRepository.findActiveByDateRange(
                cutoff, LocalDateTime.now());

        // 按日期分组，收集每天涉及的国家
        Map<LocalDate, Set<String>> countriesByDate = new LinkedHashMap<>();
        for (NewsItem item : recentNews) {
            if (item.getPublishedAt() != null) {
                String code = item.getCountry().getCode();
                // 全球流没有地理主体，与每个国家都会共现，留在图里会变成连接一切的中心节点
                if (Country.GLOBAL.equals(code)) continue;
                LocalDate date = item.getPublishedAt().toLocalDate();
                countriesByDate.computeIfAbsent(date, k -> new HashSet<>())
                        .add(code);
            }
        }

        // 共现计数矩阵
        Map<String, Map<String, Integer>> matrix = new HashMap<>();
        for (Set<String> codes : countriesByDate.values()) {
            List<String> list = new ArrayList<>(codes);
            for (int i = 0; i < list.size(); i++) {
                for (int j = i + 1; j < list.size(); j++) {
                    String a = list.get(i), b = list.get(j);
                    matrix.computeIfAbsent(a, k -> new HashMap<>())
                            .merge(b, 1, Integer::sum);
                    matrix.computeIfAbsent(b, k -> new HashMap<>())
                            .merge(a, 1, Integer::sum);
                }
            }
        }

        // Pre-load all countries to avoid N+1 queries inside the loop
        Map<String, Country> countryCache = countryRepository.findAll().stream()
                .collect(Collectors.toMap(Country::getCode, c -> c));

        // 构建 DTO，过滤 count >= 2，取前 50
        List<CountryCorrelationDTO> results = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (Map.Entry<String, Map<String, Integer>> entry : matrix.entrySet()) {
            for (Map.Entry<String, Integer> inner : entry.getValue().entrySet()) {
                if (inner.getValue() >= 2) {
                    String key = entry.getKey() + "-" + inner.getKey();
                    String reverseKey = inner.getKey() + "-" + entry.getKey();
                    if (seen.contains(key) || seen.contains(reverseKey)) continue;
                    seen.add(key);

                    Country src = countryCache.get(entry.getKey());
                    Country tgt = countryCache.get(inner.getKey());
                    if (src != null && tgt != null) {
                        results.add(new CountryCorrelationDTO(
                                entry.getKey(), src.getNameCn(),
                                inner.getKey(), tgt.getNameCn(),
                                inner.getValue()));
                    }
                }
            }
        }

        results.sort((a, b) -> b.getCount().compareTo(a.getCount()));
        return results.stream().limit(50).collect(Collectors.toList());
    }

    /**
     * 获取某日期之前的所有活跃新闻（按国家分组）。
     */
    public Map<String, List<NewsItemDTO>> getNewsHistory(LocalDate date) {
        LocalDateTime maxDate = date.atTime(23, 59, 59);
        return newsItemRepository.findActivePublishedBefore(maxDate).stream()
                .collect(Collectors.groupingBy(
                        item -> item.getCountry().getCode(),
                        Collectors.mapping(mapper::toDTO, Collectors.toList())
                ));
    }
}
