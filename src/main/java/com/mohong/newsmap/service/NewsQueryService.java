package com.mohong.newsmap.service;

import com.mohong.newsmap.dto.NewsItemDTO;
import com.mohong.newsmap.entity.Country;
import com.mohong.newsmap.entity.NewsItem;
import com.mohong.newsmap.repository.CountryRepository;
import com.mohong.newsmap.repository.NewsItemRepository;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 新闻查询服务：分页、首页时间窗分组、by-ids、按国家/标签/严重度、搜索、后台列表与详情。
 *
 * 只做读取与装配，不写库。事务注解（@Transactional(readOnly = true)）保留在
 * {@link NewsService} 门面方法上——拆分前这些注解就在那些 public 方法上，
 * 子服务在自己的调用范围内加入同一事务，语义与拆分前一致。
 */
public class NewsQueryService {

    /** 窗口内无新闻的国家回补条数，避免地图上整块国家"消失" */
    private static final int FALLBACK_PER_COUNTRY = 3;
    /** by-ids 单次最多查询条数（收藏中心用），防超大请求 */
    private static final int MAX_BY_IDS = 200;

    private final NewsItemRepository newsItemRepository;
    private final CountryRepository countryRepository;
    private final NewsDtoMapper mapper;

    public NewsQueryService(NewsItemRepository newsItemRepository,
                            CountryRepository countryRepository,
                            NewsDtoMapper mapper) {
        this.newsItemRepository = newsItemRepository;
        this.countryRepository = countryRepository;
        this.mapper = mapper;
    }

    /**
     * 分页查询新闻
     */
    public Map<String, Object> getPaginatedNews(int page, int size) {
        // 参数 clamp：防 size=1000000 全量装载与负页码
        var pageRequest = PageRequest.of(Math.max(0, page), Math.max(1, Math.min(size, 100)));
        var pageResult = newsItemRepository.findAll(pageRequest);
        List<NewsItemDTO> dtoList = pageResult.getContent().stream()
                .map(mapper::toAdminDTO).collect(Collectors.toList());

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

    /**
     * 首页地图数据：只取最近 {@code days} 天、每国最多 {@code perCountry} 条。
     *
     * 旧实现返回整表（news 只增不减，跑一个月就是上万条），而前端 9 个组件共用这份全量数据，
     * 每次推送抖动都要重传数 MB。窗口化后单次响应稳定在几百 KB 以内。
     *
     * 保底规则：窗口内没有任何新闻的国家，回补它自己的最近 FALLBACK_PER_COUNTRY 条，
     * 否则"最近没有报道"会变成"这个国家不存在"，用户无法区分两者。
     */
    public Map<String, List<NewsItemDTO>> getAllNewsGroupedByCountry(int days, int perCountry) {
        int safeDays = Math.max(1, Math.min(days, 365));
        int safePerCountry = Math.max(1, Math.min(perCountry, 200));
        LocalDateTime from = LocalDateTime.now().minusDays(safeDays);

        Map<String, List<NewsItem>> grouped = newsItemRepository.findActiveSince(from).stream()
                .collect(Collectors.groupingBy(n -> n.getCountry().getCode(),
                        LinkedHashMap::new, Collectors.toList()));

        // 按国家表顺序输出，保证前端拿到的键顺序稳定
        Map<String, List<NewsItemDTO>> result = new LinkedHashMap<>();
        for (Country country : countryRepository.findByCodeNotOrderBySortOrderAscIdAsc(Country.GLOBAL)) {
            List<NewsItem> list = grouped.get(country.getCode());
            if (list == null) {
                list = newsItemRepository.findRecentByCountry(
                        country.getCode(), PageRequest.of(0, FALLBACK_PER_COUNTRY));
            }
            if (list != null && !list.isEmpty()) {
                result.put(country.getCode(), toLimitedDTOs(list, safePerCountry));
            }
        }
        // GLOBAL 与理论上不该出现的其它代码补在末尾，保证不丢数据
        grouped.forEach((code, list) -> {
            if (!result.containsKey(code)) {
                result.put(code, toLimitedDTOs(list, safePerCountry));
            }
        });
        return result;
    }

    private List<NewsItemDTO> toLimitedDTOs(List<NewsItem> items, int limit) {
        return items.stream().limit(limit).map(mapper::toDTO).collect(Collectors.toList());
    }

    /**
     * 按 id 批量取新闻（收藏中心用）：收藏可能早于时间窗，不能依赖首页那份窗口数据。
     * 过滤已软删的条目，单次最多 MAX_BY_IDS 条。
     */
    public List<NewsItemDTO> getNewsByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        List<Long> safeIds = ids.stream()
                .filter(Objects::nonNull)
                .distinct()
                .limit(MAX_BY_IDS)
                .collect(Collectors.toList());
        Map<Long, NewsItem> byId = newsItemRepository.findAllById(safeIds).stream()
                .filter(n -> Boolean.TRUE.equals(n.getIsActive()))
                .collect(Collectors.toMap(NewsItem::getId, n -> n, (a, b) -> a));
        return safeIds.stream()
                .map(byId::get)
                .filter(Objects::nonNull)
                .map(mapper::toDTO)
                .collect(Collectors.toList());
    }

    public List<NewsItemDTO> getNewsByCountry(String countryCode) {
        return newsItemRepository.findActiveByCountryCode(countryCode.toUpperCase())
                .stream().map(mapper::toDTO).collect(Collectors.toList());
    }

    public List<NewsItemDTO> getNewsByCountryAndTag(String countryCode, String tag) {
        return newsItemRepository
                .findActiveByCountryCodeAndTag(
                        countryCode.toUpperCase(), tag.toUpperCase())
                .stream().map(mapper::toDTO).collect(Collectors.toList());
    }

    public List<NewsItemDTO> getNewsByCountryAndSeverity(String countryCode, String severity) {
        return newsItemRepository
                .findActiveByCountryCodeAndSeverity(
                        countryCode.toUpperCase(), severity.toUpperCase())
                .stream().map(mapper::toDTO).collect(Collectors.toList());
    }

    public List<NewsItemDTO> getAllNewsForAdmin() {
        return newsItemRepository.findAll()
                .stream().map(mapper::toAdminDTO).collect(Collectors.toList());
    }

    public NewsItemDTO getNewsById(Long id) {
        return newsItemRepository.findByIdAndIsActiveTrue(id)
                .map(mapper::toAdminDTO)
                .orElse(null);
    }

    public List<NewsItemDTO> searchNews(String keyword) {
        return newsItemRepository.searchActiveByKeyword(keyword)
                .stream().map(mapper::toDTO).collect(Collectors.toList());
    }
}
