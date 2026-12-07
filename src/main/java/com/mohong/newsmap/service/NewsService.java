package com.mohong.newsmap.service;

import com.mohong.newsmap.config.SseBroadcaster;
import com.mohong.newsmap.dto.CreateNewsRequest;
import com.mohong.newsmap.dto.CountryCorrelationDTO;
import com.mohong.newsmap.dto.NewsItemDTO;
import com.mohong.newsmap.dto.NewsStatisticsDTO;
import com.mohong.newsmap.dto.NewsTrendDTO;
import com.mohong.newsmap.dto.UpdateNewsRequest;
import com.mohong.newsmap.repository.CountryRepository;
import com.mohong.newsmap.repository.NewsItemRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 新闻门面服务：对外只暴露原有一组 public 方法，内部按职责委托给三个子服务。
 *
 * <ul>
 *   <li>{@link NewsQueryService}：列表/分页/时间窗分组/by-ids/搜索等只读查询；</li>
 *   <li>{@link NewsAnalyticsService}：统计、趋势、国家共现、历史回放等聚合分析；</li>
 *   <li>{@link NewsWriteService}：创建（事务外向量化分类 + 事务内落库 + 提交后聚类广播）、
 *       更新、软删；</li>
 *   <li>{@link NewsDtoMapper}：实体到 DTO 的映射与相对时间描述。</li>
 * </ul>
 *
 * 拆分刻意做了两点取舍：
 * <ol>
 *   <li>构造器签名保持拆分前的 8 参不变（{@code NewsServiceTest} 直接 new 本类），
 *       因此子服务在构造器内以纯类方式组装，而不再由 Spring 注入——若改成注入 Bean，
 *       门面构造器就会变化，测试与既有装配都要跟着改；</li>
 *   <li>事务注解仍然标在本类的 public 方法上，而不是下沉到子服务。拆分前
 *       {@code @Transactional} 就写在这些方法上，保留原位才能保证事务边界、
 *       readOnly 语义与代理行为完全一致（纯类子服务即便标注注解也不会被代理，只会成为死注解）。</li>
 * </ol>
 */
@Service
public class NewsService {

    /** 首页地图默认时间窗（天）与单国条数上限：窗口化下发，避免整表传输 */
    public static final int DEFAULT_WINDOW_DAYS = 7;
    public static final int DEFAULT_PER_COUNTRY = 30;

    private final NewsQueryService newsQueryService;
    private final NewsAnalyticsService newsAnalyticsService;
    private final NewsWriteService newsWriteService;

    public NewsService(NewsItemRepository newsItemRepository,
                       CountryRepository countryRepository,
                       SseBroadcaster sseBroadcaster,
                       EventClusterService eventClusterService,
                       EmbeddingService embeddingService,
                       EmbeddingKnnClassifier embeddingKnnClassifier,
                       LLMService llmService,
                       PlatformTransactionManager txManager) {
        NewsDtoMapper mapper = new NewsDtoMapper();
        this.newsQueryService = new NewsQueryService(newsItemRepository, countryRepository, mapper);
        this.newsAnalyticsService = new NewsAnalyticsService(newsItemRepository, countryRepository, mapper);
        this.newsWriteService = new NewsWriteService(newsItemRepository, countryRepository,
                sseBroadcaster, eventClusterService, embeddingService, embeddingKnnClassifier,
                llmService, txManager, mapper);
    }

    // ============ 读操作（委托 NewsQueryService） ============

    /**
     * 分页查询新闻
     */
    @Transactional(readOnly = true)
    public Map<String, Object> getPaginatedNews(int page, int size) {
        return newsQueryService.getPaginatedNews(page, size);
    }

    @Transactional(readOnly = true)
    public Map<String, List<NewsItemDTO>> getAllNewsGroupedByCountry() {
        return newsQueryService.getAllNewsGroupedByCountry(DEFAULT_WINDOW_DAYS, DEFAULT_PER_COUNTRY);
    }

    /**
     * 首页地图数据：只取最近 {@code days} 天、每国最多 {@code perCountry} 条。
     *
     * 窗口化下发（默认 7 天 / 单国 30 条）与保底规则（窗口内无新闻的国家回补最近 3 条）
     * 的实现在 {@link NewsQueryService}，此处仅做参数透传。
     */
    @Transactional(readOnly = true)
    public Map<String, List<NewsItemDTO>> getAllNewsGroupedByCountry(int days, int perCountry) {
        return newsQueryService.getAllNewsGroupedByCountry(days, perCountry);
    }

    /**
     * 按 id 批量取新闻（收藏中心用）：收藏可能早于时间窗，不能依赖首页那份窗口数据。
     * 过滤已软删的条目，单次最多 200 条。
     */
    @Transactional(readOnly = true)
    public List<NewsItemDTO> getNewsByIds(List<Long> ids) {
        return newsQueryService.getNewsByIds(ids);
    }

    @Transactional(readOnly = true)
    public List<NewsItemDTO> getNewsByCountry(String countryCode) {
        return newsQueryService.getNewsByCountry(countryCode);
    }

    @Transactional(readOnly = true)
    public List<NewsItemDTO> getNewsByCountryAndTag(String countryCode, String tag) {
        return newsQueryService.getNewsByCountryAndTag(countryCode, tag);
    }

    @Transactional(readOnly = true)
    public List<NewsItemDTO> getNewsByCountryAndSeverity(String countryCode, String severity) {
        return newsQueryService.getNewsByCountryAndSeverity(countryCode, severity);
    }

    @Transactional(readOnly = true)
    public List<NewsItemDTO> getAllNewsForAdmin() {
        return newsQueryService.getAllNewsForAdmin();
    }

    @Transactional(readOnly = true)
    public NewsItemDTO getNewsById(Long id) {
        return newsQueryService.getNewsById(id);
    }

    @Transactional(readOnly = true)
    public List<NewsItemDTO> searchNews(String keyword) {
        return newsQueryService.searchNews(keyword);
    }

    // ============ 统计与图分析（委托 NewsAnalyticsService） ============

    @Transactional(readOnly = true)
    public NewsStatisticsDTO getNewsStatistics() {
        return newsAnalyticsService.getNewsStatistics();
    }

    @Transactional(readOnly = true)
    public NewsTrendDTO getNewsTrends(Integer days, String countryCode) {
        return newsAnalyticsService.getNewsTrends(days, countryCode);
    }

    @Transactional(readOnly = true)
    public List<CountryCorrelationDTO> getCountryCorrelations(Integer windowDays) {
        return newsAnalyticsService.getCountryCorrelations(windowDays);
    }

    /**
     * 获取某日期之前的所有活跃新闻（按国家分组）。
     */
    @Transactional(readOnly = true)
    public Map<String, List<NewsItemDTO>> getNewsHistory(LocalDate date) {
        return newsAnalyticsService.getNewsHistory(date);
    }

    // ============ 写操作（委托 NewsWriteService） ============

    /**
     * 单条创建：管理端手工创建走这条重载，提交后逐条广播。
     */
    public NewsItemDTO createNews(CreateNewsRequest request) {
        return newsWriteService.createNews(request, true);
    }

    /**
     * @param notify 是否在提交后逐条广播 created:id。
     *               采集通道传 false：一轮几十条会触发几十次推送，改为由
     *               {@code NewsItemProcessor} 在轮末汇总广播一次 batch。
     *               管理端手工创建仍传 true，单条即时可见。
     */
    public NewsItemDTO createNews(CreateNewsRequest request, boolean notify) {
        return newsWriteService.createNews(request, notify);
    }

    @Transactional
    public NewsItemDTO updateNews(Long id, UpdateNewsRequest request) {
        return newsWriteService.updateNews(id, request);
    }

    @Transactional
    public void deleteNews(Long id) {
        newsWriteService.deleteNews(id);
    }
}
