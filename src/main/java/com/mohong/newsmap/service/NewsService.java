package com.mohong.newsmap.service;

import com.mohong.newsmap.config.SseBroadcaster;
import com.mohong.newsmap.dto.CreateNewsRequest;
import com.mohong.newsmap.dto.CountryCorrelationDTO;
import com.mohong.newsmap.dto.NewsItemDTO;
import com.mohong.newsmap.dto.NewsStatisticsDTO;
import com.mohong.newsmap.dto.NewsTrendDTO;
import com.mohong.newsmap.dto.UpdateNewsRequest;
import com.mohong.newsmap.entity.Country;
import com.mohong.newsmap.entity.NewsItem;
import com.mohong.newsmap.repository.CountryRepository;
import com.mohong.newsmap.repository.NewsItemRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class NewsService {

    private final NewsItemRepository newsItemRepository;
    private final CountryRepository countryRepository;
    private final SseBroadcaster sseBroadcaster;

    public NewsService(NewsItemRepository newsItemRepository,
                       CountryRepository countryRepository,
                       SseBroadcaster sseBroadcaster) {
        this.newsItemRepository = newsItemRepository;
        this.countryRepository = countryRepository;
        this.sseBroadcaster = sseBroadcaster;
    }

    /**
     * 分页查询新闻
     */
    @Transactional(readOnly = true)
    public Map<String, Object> getPaginatedNews(int page, int size) {
        var pageRequest = PageRequest.of(page, size);
        var pageResult = newsItemRepository.findAll(pageRequest);
        List<NewsItemDTO> dtoList = pageResult.getContent().stream()
                .map(this::toAdminDTO).collect(Collectors.toList());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("content", dtoList);
        result.put("page", page);
        result.put("size", size);
        result.put("totalElements", pageResult.getTotalElements());
        result.put("totalPages", pageResult.getTotalPages());
        result.put("first", pageResult.isFirst());
        result.put("last", pageResult.isLast());
        return result;
    }

    // ============ 读操作 ============

    @Transactional(readOnly = true)
    public Map<String, List<NewsItemDTO>> getAllNewsGroupedByCountry() {
        return newsItemRepository.findAllActive().stream()
                .collect(Collectors.groupingBy(
                        item -> item.getCountry().getCode(),
                        Collectors.mapping(this::toDTO, Collectors.toList())
                ));
    }

    @Transactional(readOnly = true)
    public List<NewsItemDTO> getNewsByCountry(String countryCode) {
        return newsItemRepository.findActiveByCountryCode(countryCode.toUpperCase())
                .stream().map(this::toDTO).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<NewsItemDTO> getNewsByCountryAndTag(String countryCode, String tag) {
        return newsItemRepository
                .findActiveByCountryCodeAndTag(
                        countryCode.toUpperCase(), tag.toUpperCase())
                .stream().map(this::toDTO).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<NewsItemDTO> getNewsByCountryAndSeverity(String countryCode, String severity) {
        return newsItemRepository
                .findActiveByCountryCodeAndSeverity(
                        countryCode.toUpperCase(), severity.toUpperCase())
                .stream().map(this::toDTO).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<NewsItemDTO> getAllNewsForAdmin() {
        return newsItemRepository.findAll()
                .stream().map(this::toAdminDTO).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public NewsItemDTO getNewsById(Long id) {
        return newsItemRepository.findByIdAndIsActiveTrue(id)
                .map(this::toAdminDTO)
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public List<NewsItemDTO> searchNews(String keyword) {
        return newsItemRepository.searchActiveByKeyword(keyword)
                .stream().map(this::toDTO).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public NewsStatisticsDTO getNewsStatistics() {
        List<NewsItem> allActive = newsItemRepository.findAllActive();
        List<NewsItem> all = newsItemRepository.findAll();

        NewsStatisticsDTO stats = new NewsStatisticsDTO();
        stats.setTotalNews(all.size());
        stats.setActiveNews(allActive.size());

        // 标签分布
        Map<String, Integer> tagDist = new LinkedHashMap<>();
        tagDist.put("TECH", 0);
        tagDist.put("ECONOMY", 0);
        tagDist.put("ENERGY", 0);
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
            String cont = n.getCountry().getContinent() != null
                    ? n.getCountry().getContinent().getCode().toUpperCase() : "UNKNOWN";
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

    // ============ 趋势分析 ============

    /**
     * 获取新闻趋势数据（按日期+标签聚合）。
     * 使用原生SQL做DB层聚合，避免全量加载到内存。
     */
    @Transactional(readOnly = true)
    public NewsTrendDTO getNewsTrends(Integer days, String countryCode) {
        LocalDateTime endDate = LocalDateTime.now();
        LocalDateTime startDate = endDate.minusDays(days != null ? days : 7);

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
                case "TECH"    -> point.setTechCount(count);
                case "ECONOMY" -> point.setEconomyCount(count);
                case "ENERGY"  -> point.setEnergyCount(count);
            }
            point.recalcTotal();
        }

        // 补全日期范围内缺失的日期
        LocalDate dStart = startDate.toLocalDate();
        LocalDate dEnd = endDate.toLocalDate();
        for (LocalDate d = dStart; !d.isAfter(dEnd); d = d.plusDays(1)) {
            pointMap.computeIfAbsent(d.toString(), NewsTrendDTO.TrendPoint::new);
        }

        NewsTrendDTO dto = new NewsTrendDTO();
        dto.setTrendPoints(new ArrayList<>(pointMap.values()));
        return dto;
    }

    // ============ 国家关联分析 ============

    /**
     * 分析国家间新闻共现关系。
     * 同一天出现新闻的国家两两配对，统计共现次数。
     */
    @Transactional(readOnly = true)
    public List<CountryCorrelationDTO> getCountryCorrelations(Integer windowDays) {
        LocalDateTime cutoff = LocalDateTime.now()
                .minusDays(windowDays != null ? windowDays : 30);
        List<NewsItem> recentNews = newsItemRepository.findActiveByDateRange(
                cutoff, LocalDateTime.now());

        // 按日期分组，收集每天涉及的国家
        Map<LocalDate, Set<String>> countriesByDate = new LinkedHashMap<>();
        for (NewsItem item : recentNews) {
            if (item.getPublishedAt() != null) {
                LocalDate date = item.getPublishedAt().toLocalDate();
                countriesByDate.computeIfAbsent(date, k -> new HashSet<>())
                        .add(item.getCountry().getCode());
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

    // ============ 历史回放 ============

    /**
     * 获取某日期之前的所有活跃新闻（按国家分组）。
     */
    @Transactional(readOnly = true)
    public Map<String, List<NewsItemDTO>> getNewsHistory(LocalDate date) {
        LocalDateTime maxDate = date.atTime(23, 59, 59);
        return newsItemRepository.findActivePublishedBefore(maxDate).stream()
                .collect(Collectors.groupingBy(
                        item -> item.getCountry().getCode(),
                        Collectors.mapping(this::toDTO, Collectors.toList())
                ));
    }

    // ============ 写操作 ============

    @Transactional
    public NewsItemDTO createNews(CreateNewsRequest request) {
        Country country = countryRepository.findByCode(request.getCountryCode().toUpperCase())
                .orElseThrow(() -> new IllegalArgumentException("国家不存在: " + request.getCountryCode()));

        NewsItem item = new NewsItem();
        item.setCountry(country);
        item.setTitle(request.getTitle());
        item.setTimeDesc(request.getTimeDesc() != null ? request.getTimeDesc() : "刚刚");
        item.setTag(request.getTag().toUpperCase());
        item.setSeverity(request.getSeverity() != null ? request.getSeverity().toUpperCase() : "STBL");
        item.setSourceUrl(request.getSourceUrl());
        item.setIsActive(true);
        item.setPublishedAt(LocalDateTime.now());

        NewsItem saved = newsItemRepository.save(item);
        sseBroadcaster.broadcastNewsUpdate("created:" + saved.getId());
        return toAdminDTO(saved);
    }

    @Transactional
    public NewsItemDTO updateNews(Long id, UpdateNewsRequest request) {
        NewsItem item = newsItemRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("新闻不存在: " + id));

        if (request.getCountryCode() != null) {
            Country country = countryRepository.findByCode(request.getCountryCode().toUpperCase())
                    .orElseThrow(() -> new IllegalArgumentException("国家不存在: " + request.getCountryCode()));
            item.setCountry(country);
        }
        if (request.getTitle() != null) item.setTitle(request.getTitle());
        if (request.getTimeDesc() != null) item.setTimeDesc(request.getTimeDesc());
        if (request.getTag() != null) item.setTag(request.getTag().toUpperCase());
        if (request.getSeverity() != null) item.setSeverity(request.getSeverity().toUpperCase());
        if (request.getSourceUrl() != null) item.setSourceUrl(request.getSourceUrl());

        NewsItem saved = newsItemRepository.save(item);
        sseBroadcaster.broadcastNewsUpdate("updated:" + saved.getId());
        return toAdminDTO(saved);
    }

    @Transactional
    public void deleteNews(Long id) {
        NewsItem item = newsItemRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("新闻不存在: " + id));
        item.setIsActive(false);
        newsItemRepository.save(item);
        sseBroadcaster.broadcastNewsUpdate("deleted:" + id);
    }

    // ============ 转换 ============

    /** 前端展示用 DTO（含 id、sourceUrl 用于详情弹窗，向后兼容） */
    private NewsItemDTO toDTO(NewsItem item) {
        NewsItemDTO dto = new NewsItemDTO(
                item.getTitle(),
                item.getTimeDesc(),
                item.getTag(),
                item.getSeverity()
        );
        dto.setId(item.getId());
        dto.setSourceUrl(item.getSourceUrl());
        dto.setCountryCode(item.getCountry().getCode());
        dto.setPublishedAt(item.getPublishedAt() != null ? item.getPublishedAt().toString() : null);
        return dto;
    }

    /** 管理后台用 DTO（含 id、countryCode、sourceUrl） */
    private NewsItemDTO toAdminDTO(NewsItem item) {
        NewsItemDTO dto = new NewsItemDTO();
        dto.setId(item.getId());
        dto.setTitle(item.getTitle());
        dto.setTime(item.getTimeDesc());
        dto.setTag(item.getTag());
        dto.setSeverity(item.getSeverity());
        dto.setCountryCode(item.getCountry().getCode());
        dto.setSourceUrl(item.getSourceUrl());
        dto.setIsActive(item.getIsActive());
        dto.setPublishedAt(item.getPublishedAt() != null ? item.getPublishedAt().toString() : null);
        return dto;
    }
}