package com.mohong.newsmap.repository;

import com.mohong.newsmap.entity.NewsItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface NewsItemRepository extends JpaRepository<NewsItem, Long> {

    @Query("SELECT n FROM NewsItem n WHERE n.country.code = :code " +
           "AND n.tag = :tag AND n.isActive = true ORDER BY n.publishedAt DESC")
    List<NewsItem> findActiveByCountryCodeAndTag(@Param("code") String countryCode,
                                                  @Param("tag") String tag);

    @Query("SELECT n FROM NewsItem n WHERE n.country.code = :code " +
           "AND n.severity = :severity AND n.isActive = true ORDER BY n.publishedAt DESC")
    List<NewsItem> findActiveByCountryCodeAndSeverity(@Param("code") String countryCode,
                                                       @Param("severity") String severity);

    @Query("SELECT n FROM NewsItem n WHERE n.isActive = true ORDER BY n.publishedAt DESC")
    List<NewsItem> findAllActive();

    /**
     * 时间窗内的活跃新闻（带国家，避免逐条懒加载）。
     * 首页地图只展示"最近 N 天"，不再整表下发——这是 /api/news 窗口化改造的底层查询。
     */
    @Query("SELECT n FROM NewsItem n JOIN FETCH n.country WHERE n.isActive = true " +
           "AND n.publishedAt >= :from ORDER BY n.publishedAt DESC")
    List<NewsItem> findActiveSince(@Param("from") LocalDateTime from);

    /**
     * 某国最近若干条（窗口内无新闻时的保底查询），保证地图上不会整块国家凭空消失。
     * 只对 to-one 关联做 JOIN FETCH，可安全配合 Pageable。
     */
    @Query("SELECT n FROM NewsItem n JOIN FETCH n.country WHERE n.isActive = true " +
           "AND n.country.code = :code ORDER BY n.publishedAt DESC")
    List<NewsItem> findRecentByCountry(@Param("code") String code, Pageable pageable);

    @Query("SELECT n FROM NewsItem n WHERE n.country.code = :code " +
           "AND n.isActive = true ORDER BY n.publishedAt DESC")
    List<NewsItem> findActiveByCountryCode(@Param("code") String code);

    boolean existsByTitle(String title);

    Optional<NewsItem> findByIdAndIsActiveTrue(Long id);

    @Query("SELECT n FROM NewsItem n WHERE n.isActive = true " +
           "AND LOWER(n.title) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
           "ORDER BY n.publishedAt DESC")
    List<NewsItem> searchActiveByKeyword(@Param("keyword") String keyword);

    // ============ 趋势分析：按日期+标签聚合 ============

    @Query(value = "SELECT DATE(n.published_at) AS d, n.tag AS t, COUNT(*) AS c " +
           "FROM news_item n WHERE n.is_active = true " +
           "AND n.published_at >= :startDate AND n.published_at < :endDate " +
           "GROUP BY d, n.tag ORDER BY d ASC", nativeQuery = true)
    List<Object[]> countByDateRange(@Param("startDate") LocalDateTime start,
                                    @Param("endDate") LocalDateTime end);

    @Query(value = "SELECT DATE(n.published_at) AS d, n.tag AS t, COUNT(*) AS c " +
           "FROM news_item n JOIN country co ON n.country_id = co.id " +
           "WHERE n.is_active = true AND co.code = :countryCode " +
           "AND n.published_at >= :startDate AND n.published_at < :endDate " +
           "GROUP BY d, n.tag ORDER BY d ASC", nativeQuery = true)
    List<Object[]> countByDateRangeAndCountry(@Param("countryCode") String code,
                                              @Param("startDate") LocalDateTime start,
                                              @Param("endDate") LocalDateTime end);

    // ============ 历史回放：按日期范围查询 ============

    @Query("SELECT n FROM NewsItem n WHERE n.isActive = true " +
           "AND n.publishedAt <= :maxDate ORDER BY n.publishedAt DESC")
    List<NewsItem> findActivePublishedBefore(@Param("maxDate") LocalDateTime maxDate);

    @Query("SELECT n FROM NewsItem n WHERE n.isActive = true " +
           "AND n.publishedAt >= :startDate AND n.publishedAt < :endDate " +
           "ORDER BY n.publishedAt DESC")
    List<NewsItem> findActiveByDateRange(@Param("startDate") LocalDateTime start,
                                         @Param("endDate") LocalDateTime end);

    // ============ 事件聚类 ============

    /** 回填用：按时间从早到晚遍历全部有效新闻（连同国家一起取出，避免懒加载） */
    @Query("SELECT n FROM NewsItem n JOIN FETCH n.country " +
           "WHERE n.isActive = true ORDER BY n.publishedAt ASC, n.id ASC")
    List<NewsItem> findAllActiveOldestFirst();

    /** 某事件下的全部报道（树的子节点，按时间升序）。fetch 国家：detail 接口要读 n.country.code，且无打开会话 */
    @Query("SELECT n FROM NewsItem n JOIN FETCH n.country WHERE n.event.id = :eventId AND n.isActive = true " +
           "ORDER BY n.publishedAt ASC, n.id ASC")
    List<NewsItem> findActiveByEventId(@Param("eventId") Long eventId);

    /** 尚未归入事件的有效新闻数（判断是否需要回填） */
    @Query("SELECT COUNT(n) FROM NewsItem n WHERE n.isActive = true AND n.event IS NULL")
    long countActiveWithoutEvent();

    @Modifying
    @Query(value = "UPDATE news_item SET event_id = NULL", nativeQuery = true)
    void clearEventLinks();

    // ============ 向量（分类 kNN + 聚类向量通道） ============

    /** kNN 分类种子：全部有向量的非 GENERAL 有效新闻（只取 tag 与 embedding 两列） */
    @Query("SELECT n.tag, n.embedding FROM NewsItem n " +
           "WHERE n.isActive = true AND n.tag <> 'GENERAL' AND n.embedding IS NOT NULL")
    List<Object[]> findTagEmbeddingPairs();

    /** 逐条回填向量（重建/补算用；由调用方事务包裹，批量分批调用） */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "UPDATE news_item SET embedding = :embedding WHERE id = :id", nativeQuery = true)
    void updateEmbedding(@Param("id") Long id, @Param("embedding") byte[] embedding);

    // ============ 每日简报 ============

    /** 批量取标题与摘要（简报一句话摘要用），避免逐事件查库 */
    @Query("SELECT n.id, n.title, n.summary FROM NewsItem n WHERE n.id IN :ids")
    List<Object[]> findIdTitleSummaryPairs(@Param("ids") java.util.Collection<Long> ids);

    /** 最近一条有效新闻的日期（简报默认展示「最新有数据的一天」） */
    @Query(value = "SELECT MAX(DATE(n.published_at)) FROM news_item n WHERE n.is_active = true",
           nativeQuery = true)
    java.sql.Date findLatestPublishedDate();

    /** 有数据的最近若干天（前端日期切换用） */
    @Query(value = "SELECT DATE(n.published_at) AS d, COUNT(*) AS c FROM news_item n " +
           "WHERE n.is_active = true GROUP BY d ORDER BY d DESC LIMIT :limit",
           nativeQuery = true)
    List<Object[]> findRecentPublishedDates(@Param("limit") int limit);

    /** 简报核心聚合：某一天内每个事件有几条报道、首末报道时间 */
    @Query("SELECT n.event.id, COUNT(n), MIN(n.publishedAt), MAX(n.publishedAt) FROM NewsItem n " +
           "WHERE n.isActive = true AND n.event IS NOT NULL " +
           "AND n.publishedAt >= :start AND n.publishedAt < :end GROUP BY n.event.id")
    List<Object[]> aggregateEventByRange(@Param("start") LocalDateTime start,
                                         @Param("end") LocalDateTime end);

    /** 某一天内 (事件id, 新闻id) 对，按时间升序，供前端做已读判定 */
    @Query("SELECT n.event.id, n.id FROM NewsItem n " +
           "WHERE n.isActive = true AND n.event IS NOT NULL " +
           "AND n.publishedAt >= :start AND n.publishedAt < :end " +
           "ORDER BY n.publishedAt ASC, n.id ASC")
    List<Object[]> findEventNewsPairs(@Param("start") LocalDateTime start,
                                      @Param("end") LocalDateTime end);

    @Query("SELECT n.severity, COUNT(n) FROM NewsItem n WHERE n.isActive = true " +
           "AND n.publishedAt >= :start AND n.publishedAt < :end GROUP BY n.severity")
    List<Object[]> countSeverityByRange(@Param("start") LocalDateTime start,
                                        @Param("end") LocalDateTime end);

    /**
     * 按国家统计报道量。**故意保留「全球」行**：它是真实存在的归属，
     * 抹掉会让简报/周报的总量与增速失真；「全球」占比本身也是有用信号
     * （占比越高说明越多新闻无法归到单一国家）。
     */
    @Query("SELECT n.country.code, n.country.nameCn, COUNT(n) FROM NewsItem n WHERE n.isActive = true " +
           "AND n.publishedAt >= :start AND n.publishedAt < :end " +
           "GROUP BY n.country.code, n.country.nameCn ORDER BY COUNT(n) DESC")
    List<Object[]> countCountryByRange(@Param("start") LocalDateTime start,
                                       @Param("end") LocalDateTime end);

    // ============ 关注订阅：lastSeenAt 之后的新增报道数（实时计算，不冗余存储） ============

    @Query("SELECT COUNT(n) FROM NewsItem n WHERE n.isActive = true " +
           "AND n.country.code = :code AND n.publishedAt > :after")
    long countActiveByCountryAfter(@Param("code") String code, @Param("after") LocalDateTime after);

    @Query("SELECT COUNT(n) FROM NewsItem n WHERE n.isActive = true " +
           "AND n.tag = :tag AND n.publishedAt > :after")
    long countActiveByTagAfter(@Param("tag") String tag, @Param("after") LocalDateTime after);

    @Query("SELECT n.id FROM NewsItem n WHERE n.isActive = true " +
           "AND n.tag = :tag AND n.publishedAt > :after ORDER BY n.publishedAt DESC")
    List<Long> findActiveByTagAfter(@Param("tag") String tag, @Param("after") LocalDateTime after,
                                    Pageable pageable);

    @Query("SELECT COUNT(n) FROM NewsItem n WHERE n.isActive = true " +
           "AND n.event.id = :eventId AND n.publishedAt > :after")
    long countActiveByEventAfter(@Param("eventId") Long eventId, @Param("after") LocalDateTime after);

    /** 事件内活跃报道 id（新→旧），配合 Pageable 取最新一条 */
    @Query("SELECT n.id FROM NewsItem n WHERE n.isActive = true " +
           "AND n.event.id = :eventId ORDER BY n.publishedAt DESC")
    List<Long> findActiveIdsByEvent(@Param("eventId") Long eventId, Pageable pageable);

    @Query("SELECT COUNT(n) FROM NewsItem n WHERE n.isActive = true " +
           "AND n.publishedAt >= :start AND n.publishedAt < :end")
    long countActiveByDateRange(@Param("start") LocalDateTime start,
                                @Param("end") LocalDateTime end);
}
