package com.mohong.newsmap.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * 采集轮结果落库（每 30 分钟一行，保留 14 天）。
 *
 * 内存里的 {@code FetchHealthService} 只保留 48 轮且重启清零——排查「昨天 GDELT 什么时段被限流」
 * 这类跨重启问题只能翻日志，所以每轮结束追加一行。运维指标不是业务数据，
 * 除按天聚合外不做任何查询，过期直接删。
 */
@Entity
@Table(name = "fetch_round")
public class FetchRound {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 轮开始时间 */
    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    /** 轮耗时（毫秒） */
    @Column(name = "duration_ms", nullable = false)
    private Integer durationMs;

    @Column(name = "media_new", nullable = false)
    private Integer mediaNew;

    @Column(name = "gdelt_new", nullable = false)
    private Integer gdeltNew;

    @Column(name = "country_new", nullable = false)
    private Integer countryNew;

    @Column(name = "total_new", nullable = false)
    private Integer totalNew;

    /** 国家源通道本轮成功/失败源数 */
    @Column(name = "country_ok", nullable = false)
    private Integer countryOk;

    @Column(name = "country_failed", nullable = false)
    private Integer countryFailed;

    /** 轮结束时 GDELT / rss2json 是否处于熔断或冷却 */
    @Column(name = "gdelt_blocked", nullable = false)
    private Boolean gdeltBlocked;

    @Column(name = "proxy_cooldown", nullable = false)
    private Boolean proxyCooldown;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }
    public Integer getDurationMs() { return durationMs; }
    public void setDurationMs(Integer durationMs) { this.durationMs = durationMs; }
    public Integer getMediaNew() { return mediaNew; }
    public void setMediaNew(Integer mediaNew) { this.mediaNew = mediaNew; }
    public Integer getGdeltNew() { return gdeltNew; }
    public void setGdeltNew(Integer gdeltNew) { this.gdeltNew = gdeltNew; }
    public Integer getCountryNew() { return countryNew; }
    public void setCountryNew(Integer countryNew) { this.countryNew = countryNew; }
    public Integer getTotalNew() { return totalNew; }
    public void setTotalNew(Integer totalNew) { this.totalNew = totalNew; }
    public Integer getCountryOk() { return countryOk; }
    public void setCountryOk(Integer countryOk) { this.countryOk = countryOk; }
    public Integer getCountryFailed() { return countryFailed; }
    public void setCountryFailed(Integer countryFailed) { this.countryFailed = countryFailed; }
    public Boolean getGdeltBlocked() { return gdeltBlocked; }
    public void setGdeltBlocked(Boolean gdeltBlocked) { this.gdeltBlocked = gdeltBlocked; }
    public Boolean getProxyCooldown() { return proxyCooldown; }
    public void setProxyCooldown(Boolean proxyCooldown) { this.proxyCooldown = proxyCooldown; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
