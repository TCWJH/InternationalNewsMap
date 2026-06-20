package com.mohong.newsmap.repository;

import com.mohong.newsmap.entity.NewsItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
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
}
