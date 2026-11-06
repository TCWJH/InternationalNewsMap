package com.mohong.newsmap.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * 新闻事件：把「同一事件的后续报道」聚合为一个节点。
 *
 * 结构约定：
 *  - 事件本身是树的根，title 取自最早一篇报道的标题；
 *  - 归属于该事件的 news_item 是子节点，按 publishedAt 升序构成演化链；
 *  - 14 天（可配置）内无新报道的事件自动置为 CLOSED，不再参与归并。
 */
@Entity
@Table(name = "news_event", indexes = {
        @Index(name = "idx_event_country_tag", columnList = "country_id,tag"),
        @Index(name = "idx_event_last_seen", columnList = "last_seen")
})
public class NewsEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "country_id", nullable = false)
    private Country country;

    /** 事件标题（首篇报道） */
    @Column(name = "title", nullable = false, length = 500)
    private String title;

    /** 最新一篇报道标题，用于列表展示「最新进展」 */
    @Column(name = "latest_title", length = 500)
    private String latestTitle;

    @Column(name = "tag", nullable = false, length = 20)
    private String tag;

    /** 事件内出现过的最高严重度 */
    @Column(name = "severity", nullable = false, length = 10)
    private String severity = "STBL";

    /** 合并后的关键词集合（逗号分隔），用于后续匹配与调试 */
    @Column(name = "keywords", length = 1000)
    private String keywords;

    /**
     * 事件语义中心向量（成员新闻向量的运行均值，L2 归一化后存储）。
     * 每并入一条报道就向新向量微移，让事件语义随报道演进；可为空（向量功能停用时）。
     */
    @Lob
    @Column(name = "embedding", columnDefinition = "LONGBLOB")
    private byte[] embedding;

    @Column(name = "news_count", nullable = false, columnDefinition = "integer default 0")
    private Integer newsCount = 0;

    @Column(name = "first_seen", nullable = false)
    private LocalDateTime firstSeen;

    @Column(name = "last_seen", nullable = false)
    private LocalDateTime lastSeen;

    /** ACTIVE / CLOSED */
    @Column(name = "status", nullable = false, length = 10)
    private String status = "ACTIVE";

    @Column(name = "created_at", nullable = false, updatable = false, columnDefinition = "datetime(6) default CURRENT_TIMESTAMP(6)")
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false, columnDefinition = "datetime(6) default CURRENT_TIMESTAMP(6) on update CURRENT_TIMESTAMP(6)")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }

    public Country getCountry() { return country; }
    public void setCountry(Country country) { this.country = country; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getLatestTitle() { return latestTitle; }
    public void setLatestTitle(String latestTitle) { this.latestTitle = latestTitle; }

    public String getTag() { return tag; }
    public void setTag(String tag) { this.tag = tag; }

    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }

    public String getKeywords() { return keywords; }
    public void setKeywords(String keywords) { this.keywords = keywords; }

    public byte[] getEmbedding() { return embedding; }
    public void setEmbedding(byte[] embedding) { this.embedding = embedding; }

    public Integer getNewsCount() { return newsCount; }
    public void setNewsCount(Integer newsCount) { this.newsCount = newsCount; }

    public LocalDateTime getFirstSeen() { return firstSeen; }
    public void setFirstSeen(LocalDateTime firstSeen) { this.firstSeen = firstSeen; }

    public LocalDateTime getLastSeen() { return lastSeen; }
    public void setLastSeen(LocalDateTime lastSeen) { this.lastSeen = lastSeen; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
