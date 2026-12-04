package com.mohong.newsmap.repository;

import com.mohong.newsmap.entity.NewsEvent;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface NewsEventRepository extends JpaRepository<NewsEvent, Long> {

    /**
     * 归并候选事件：同国家、状态 ACTIVE、最近 N 天内仍有报道。
     * 标签不在此处硬过滤——同一事件的标签可能漂移（经济 → 政治 → 防务），
     * 由 EventClusterService 在相似度计算时对同标签给予小幅加权。
     */
    @Query("SELECT e FROM NewsEvent e WHERE e.country.code = :code " +
           "AND e.status = 'ACTIVE' AND e.lastSeen >= :since " +
           "ORDER BY e.lastSeen DESC")
    List<NewsEvent> findCandidates(@Param("code") String countryCode,
                                   @Param("since") LocalDateTime since,
                                   Pageable pageable);

    @Query("SELECT e FROM NewsEvent e WHERE e.status = 'ACTIVE' AND e.lastSeen >= :since " +
           "ORDER BY e.lastSeen DESC")
    List<NewsEvent> findActiveSince(@Param("since") LocalDateTime since);

    /** 详情页用：单事件连同国家取出。open-in-view 关闭后，controller 里摸 e.country 会 LazyInitializationException */
    @Query("SELECT e FROM NewsEvent e JOIN FETCH e.country WHERE e.id = :id")
    Optional<NewsEvent> findWithCountryById(@Param("id") Long id);

    /**
     * 跨事件对齐扫描用：连同国家一次取出，避免 N+1。
     * 与 findActiveSince 的区别只在 fetch join——对齐要读 country.code 做主体国兜底。
     */
    @Query("SELECT e FROM NewsEvent e JOIN FETCH e.country WHERE e.status = 'ACTIVE' " +
           "AND e.lastSeen >= :since ORDER BY e.lastSeen DESC")
    List<NewsEvent> findActiveSinceWithCountry(@Param("since") LocalDateTime since);

    @Query("SELECT COUNT(e) FROM NewsEvent e WHERE e.status = 'ACTIVE'")
    long countActive();

    /** 批量取事件（连同国家），避免简报循环里 N+1 */
    @Query("SELECT e FROM NewsEvent e JOIN FETCH e.country WHERE e.id IN :ids")
    List<NewsEvent> findAllWithCountryByIds(@Param("ids") java.util.Collection<Long> ids);

    /** 关闭长期无新报道的事件（status ACTIVE → CLOSED） */
    @Modifying
    @Query("UPDATE NewsEvent e SET e.status = 'CLOSED' " +
           "WHERE e.status = 'ACTIVE' AND e.lastSeen < :threshold")
    int closeStale(@Param("threshold") LocalDateTime threshold);

    /** 统计某时间段内「新起」的事件数（firstSeen 落在区间内，不看当前状态） */
    @Query("SELECT COUNT(e) FROM NewsEvent e WHERE e.firstSeen >= :start AND e.firstSeen < :end")
    long countByFirstSeenRange(@Param("start") LocalDateTime start,
                               @Param("end") LocalDateTime end);

    /** 聚类质检：随机抽 N 个活跃事件（至少 minNews 条报道）供人工评估归并质量 */
    @Query(value = "SELECT * FROM news_event WHERE status = 'ACTIVE' AND news_count >= :minNews " +
           "ORDER BY RAND() LIMIT :limit", nativeQuery = true)
    List<NewsEvent> findRandomActive(@Param("minNews") int minNews, @Param("limit") int limit);
}
