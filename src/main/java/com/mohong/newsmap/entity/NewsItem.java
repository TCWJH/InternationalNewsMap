package com.mohong.newsmap.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "news_item", indexes = {
        // 简报/周报/统计的核心过滤条件都是 (is_active, published_at)，必须走索引
        @Index(name = "idx_news_active_published", columnList = "is_active, published_at"),
        @Index(name = "idx_news_tag", columnList = "tag")
})
public class NewsItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "country_id", nullable = false)
    private Country country;

    @Column(name = "title", nullable = false, length = 500)
    private String title;

    /**
     * 摘要：RSS 自带的正文首段（Google News 的 description 是一堆链接，不入库；
     * NPR/France24 这类媒体源才有真实摘要）。用于详情页展示与聚类词元提取。
     */
    @Column(name = "summary", length = 1000)
    private String summary;

    @Column(name = "time_desc", nullable = false, length = 100)
    private String timeDesc;

    @Column(name = "tag", nullable = false, length = 20)
    private String tag;

    @Column(name = "severity", nullable = false, length = 10)
    private String severity = "STBL";

    @Column(name = "source_url", length = 1000)
    private String sourceUrl;

    /**
     * 标题+摘要的语义向量（all-MiniLM-L6-v2，384 维 float，LITTLE_ENDIAN 序列化为 1536 字节）。
     * 为空表示尚未计算（旧数据/模型停用期间入库）——分类 kNN 与聚类向量通道都会容忍 null。
     */
    @Lob
    @Column(name = "embedding", columnDefinition = "LONGBLOB")
    private byte[] embedding;

    @Column(name = "is_active", nullable = false, columnDefinition = "tinyint(1) default 1")
    private Boolean isActive = true;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    /** 所属事件（同一事件的后续报道指向同一个 NewsEvent）。可为空：事件聚类前的历史数据 */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id")
    private NewsEvent event;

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

    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }

    public String getTimeDesc() { return timeDesc; }
    public void setTimeDesc(String timeDesc) { this.timeDesc = timeDesc; }

    public String getTag() { return tag; }
    public void setTag(String tag) { this.tag = tag; }

    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }

    public String getSourceUrl() { return sourceUrl; }
    public void setSourceUrl(String sourceUrl) { this.sourceUrl = sourceUrl; }

    public byte[] getEmbedding() { return embedding; }
    public void setEmbedding(byte[] embedding) { this.embedding = embedding; }

    public Boolean getIsActive() { return isActive; }
    public void setIsActive(Boolean isActive) { this.isActive = isActive; }

    public LocalDateTime getPublishedAt() { return publishedAt; }
    public void setPublishedAt(LocalDateTime publishedAt) { this.publishedAt = publishedAt; }

    public NewsEvent getEvent() { return event; }
    public void setEvent(NewsEvent event) { this.event = event; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}