package com.mohong.newsmap.entity;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 每日简报快照。
 *
 * 设计意图：简报一旦生成就应「冻结」——同一历史日期的内容每次打开都一样，
 * 否则排名会随采集不断跳动，失去「回顾今天发生了什么」的意义。
 * 因此把渲染好的 DTO 序列化成 JSON 落库，读取时直接返回。
 * 今日的简报允许按 15 分钟粒度刷新（页面上标注「数据截至 HH:mm」）。
 */
@Entity
@Table(name = "daily_briefing",
       uniqueConstraints = @UniqueConstraint(name = "uk_brief_date", columnNames = "brief_date"))
public class DailyBriefing {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "brief_date", nullable = false)
    private LocalDate briefDate;

    /** 序列化后的 BriefingDTO（JSON） */
    @Lob
    @Column(name = "payload", nullable = false, columnDefinition = "LONGTEXT")
    private String payload;

    @Column(name = "generated_at", nullable = false)
    private LocalDateTime generatedAt;

    @Column(name = "news_count", nullable = false, columnDefinition = "integer default 0")
    private Integer newsCount = 0;

    @Column(name = "event_count", nullable = false, columnDefinition = "integer default 0")
    private Integer eventCount = 0;

    public Long getId() { return id; }

    public LocalDate getBriefDate() { return briefDate; }
    public void setBriefDate(LocalDate briefDate) { this.briefDate = briefDate; }

    public String getPayload() { return payload; }
    public void setPayload(String payload) { this.payload = payload; }

    public LocalDateTime getGeneratedAt() { return generatedAt; }
    public void setGeneratedAt(LocalDateTime generatedAt) { this.generatedAt = generatedAt; }

    public Integer getNewsCount() { return newsCount; }
    public void setNewsCount(Integer newsCount) { this.newsCount = newsCount; }

    public Integer getEventCount() { return eventCount; }
    public void setEventCount(Integer eventCount) { this.eventCount = eventCount; }
}
