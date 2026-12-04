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
import com.mohong.newsmap.util.ContinentInference;
import com.mohong.newsmap.repository.NewsItemRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class NewsService {

    private static final Logger log = LoggerFactory.getLogger(NewsService.class);

    private final NewsItemRepository newsItemRepository;
    private final CountryRepository countryRepository;
    private final SseBroadcaster sseBroadcaster;
    private final EventClusterService eventClusterService;
    private final EmbeddingService embeddingService;
    private final EmbeddingKnnClassifier embeddingKnnClassifier;
    private final LLMService llmService;
    /** 手工事务模板：入库事务只包实体装配与 save，LLM 分类等在事务外完成 */
    private final TransactionTemplate txTemplate;

    public NewsService(NewsItemRepository newsItemRepository,
                       CountryRepository countryRepository,
                       SseBroadcaster sseBroadcaster,
                       EventClusterService eventClusterService,
                       EmbeddingService embeddingService,
                       EmbeddingKnnClassifier embeddingKnnClassifier,
                       LLMService llmService,
                       PlatformTransactionManager txManager) {
        this.newsItemRepository = newsItemRepository;
        this.countryRepository = countryRepository;
        this.sseBroadcaster = sseBroadcaster;
        this.eventClusterService = eventClusterService;
        this.embeddingService = embeddingService;
        this.embeddingKnnClassifier = embeddingKnnClassifier;
        this.llmService = llmService;
        this.txTemplate = new TransactionTemplate(txManager);
    }

    /**
     * 分页查询新闻
     */
    @Transactional(readOnly = true)
    public Map<String, Object> getPaginatedNews(int page, int size) {
        // 参数 clamp：防 size=1000000 全量装载与负页码
        var pageRequest = PageRequest.of(Math.max(0, page), Math.max(1, Math.min(size, 100)));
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

    // ============ 趋势分析 ============

    /**
     * 获取新闻趋势数据（按日期+标签聚合）。
     * 使用原生SQL做DB层聚合，避免全量加载到内存。
     */
    @Transactional(readOnly = true)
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

    public NewsItemDTO createNews(CreateNewsRequest request) {
        // 下面三段都在事务外执行：国家查询、ONNX 向量化、语义分类（可能调 LLM，单次 4~20 秒）。
        // 若放进事务，每条入库都会占着数据库连接几十秒，采集一轮几十条就能把连接池拖住。
        Country country = countryRepository.findByCode(request.getCountryCode().toUpperCase())
                .orElseThrow(() -> new IllegalArgumentException("国家不存在: " + request.getCountryCode()));

        // 语义向量：标题+摘要编码（模型停用时为 null，所有下游环节容忍空值）。
        // 在写实体前算好——kNN 兜底与聚类向量通道共用这一份。
        String embedText = request.getTitle()
                + (request.getSummary() != null ? " " + request.getSummary() : "");
        float[] vec = embeddingService.embed(embedText);

        String tag = request.getTag() != null ? request.getTag().toUpperCase() : "GENERAL";
        if ("GENERAL".equals(tag)) {
            // 两道语义兜底：先 kNN（存量样本近邻投票，毫秒级），未命中再 LLM（真正读懂内容，秒级+有日配额）。
            // 两道都放弃才保持 GENERAL，宁缺毋滥。
            Optional<String> inferred = embeddingKnnClassifier.classify(embedText, vec);
            if (inferred.isPresent()) {
                tag = inferred.get();
                log.info("PRTS TAG: kNN 兜底分类 {} - {}", tag, request.getTitle());
            } else {
                Optional<String> llmTag = llmService.classifyTag(request.getTitle(), request.getSummary());
                if (llmTag.isPresent()) {
                    tag = llmTag.get();
                    log.info("PRTS TAG: LLM 语义分类 {} - {}", tag, request.getTitle());
                }
            }
        }

        final String resolvedTag = tag;
        return txTemplate.execute(status -> persistNews(request, country, vec, resolvedTag));
    }

    /** 事务内部分：仅实体装配与落库（毫秒级），分类与向量已在外层算好 */
    private NewsItemDTO persistNews(CreateNewsRequest request, Country country, float[] vec, String tag) {
        NewsItem item = new NewsItem();
        item.setCountry(country);
        item.setTitle(request.getTitle());
        item.setSummary(normalizeSummary(request.getSummary()));
        item.setTimeDesc(request.getTimeDesc() != null ? request.getTimeDesc() : "刚刚");
        item.setTag(tag);
        item.setSeverity(request.getSeverity() != null ? request.getSeverity().toUpperCase() : "STBL");
        item.setSourceUrl(request.getSourceUrl());
        item.setEmbedding(EmbeddingService.toBytes(vec));
        item.setIsActive(true);
        // 优先使用 RSS 解析出的真实发布时间；后台手工创建时才落到当前时间
        item.setPublishedAt(request.getPublishedAt() != null
                ? request.getPublishedAt()
                : LocalDateTime.now());

        NewsItem saved = newsItemRepository.save(item);

        // 非 GENERAL 的已分类新闻注册为 kNN 种子，分类器随数据生长
        embeddingKnnClassifier.addSample(tag, vec);

        // 事件聚类与 SSE 广播放到事务提交之后执行：
        // 1) 聚类内部的仓库异常不会把本事务标记 rollback-only，"聚类失败不阻断入库"才真正成立；
        // 2) 广播时数据必然已提交可见，客户端刷新不会查空。
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    attachAndBroadcast(saved);
                }
            });
        } else {
            attachAndBroadcast(saved);
        }
        return toAdminDTO(saved);
    }

    /** 事务提交后挂接事件并广播；失败只记日志 */
    private void attachAndBroadcast(NewsItem saved) {
        try {
            eventClusterService.attachToEvent(saved);
        } catch (Exception e) {
            log.warn("EVENT: 聚类失败（新闻已入库）id={} - {}", saved.getId(), e.getMessage());
        }
        sseBroadcaster.broadcastNewsUpdate("created:" + saved.getId());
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
                relativeTimeDesc(item),
                item.getTag(),
                item.getSeverity()
        );
        dto.setId(item.getId());
        dto.setSummary(item.getSummary());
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
        dto.setSummary(item.getSummary());
        dto.setTime(relativeTimeDesc(item));
        dto.setTag(item.getTag());
        dto.setSeverity(item.getSeverity());
        dto.setCountryCode(item.getCountry().getCode());
        dto.setSourceUrl(item.getSourceUrl());
        dto.setIsActive(item.getIsActive());
        dto.setPublishedAt(item.getPublishedAt() != null ? item.getPublishedAt().toString() : null);
        return dto;
    }

    /**
     * 摘要归一：压制换行与连续空白、去掉首尾空白、超长截断。
     * RSS 摘要常带 <p> 剥除后留下的多个空格，直接入库会让卡片里出现大片空白。
     */
    private static String normalizeSummary(String summary) {
        if (summary == null) return null;
        String cleaned = summary.replaceAll("\\s+", " ").trim();
        if (cleaned.isEmpty()) return null;
        return cleaned.length() > 1000 ? cleaned.substring(0, 997) + "..." : cleaned;
    }

    /**
     * 根据 publishedAt 动态计算"X分钟前/X小时前"等相对时间描述，
     * 替代入库时固化在 time_desc 字段里的静态快照，避免时间描述永久过期。
     */
    private static String relativeTimeDesc(NewsItem item) {
        LocalDateTime publishedAt = item.getPublishedAt();
        if (publishedAt == null) {
            return item.getTimeDesc() != null ? item.getTimeDesc() : "刚刚";
        }
        long minutes = ChronoUnit.MINUTES.between(publishedAt, LocalDateTime.now());
        if (minutes < 1) return "刚刚";
        if (minutes < 60) return minutes + "分钟前";
        long hours = minutes / 60;
        if (hours < 24) return hours + "小时前";
        long days = hours / 24;
        if (days < 30) return days + "天前";
        return publishedAt.toLocalDate().toString();
    }
}