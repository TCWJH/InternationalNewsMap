package com.mohong.newsmap.repository;

import com.mohong.newsmap.entity.FetchRound;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface FetchRoundRepository extends JpaRepository<FetchRound, Long> {

    /** 过期清理：每轮结束顺带删一次（30 分钟一次的频率无压力） */
    @Modifying
    @Query("DELETE FROM FetchRound f WHERE f.startedAt < :cutoff")
    int deleteByStartedAtBefore(@Param("cutoff") LocalDateTime cutoff);

    /**
     * 14 天内的全部轮次行（每 30 分钟一行，最多 ~700 行），按天聚合在服务层内存完成。
     * 不在 JPQL 里做 DATE() 分组聚合：Hibernate 6 对 date() 函数的方言支持需要在真实端点上
     * 才能验证，而这里的行量小到内存聚合零成本——少一个只在运行时才能炸的坑。
     */
    @Query("SELECT f.startedAt, f.totalNew, f.mediaNew, f.gdeltNew, f.countryNew, " +
           "f.countryOk, f.countryFailed FROM FetchRound f WHERE f.startedAt >= :since " +
           "ORDER BY f.startedAt ASC")
    List<Object[]> findRoundsSince(@Param("since") LocalDateTime since);
}
