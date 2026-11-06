package com.mohong.newsmap.dto;

/**
 * 新闻条目 DTO — 统一用于前端展示和管理后台。
 * 前端展示时 id/countryCode/isActive/sourceUrl/publishedAt 可为 null。
 */
public class NewsItemDTO {

    private Long id;
    private String title;
    /** 摘要：RSS 正文首段，媒体源才有；Google News 源为空 */
    private String summary;
    private String time;
    private String tag;
    private String severity;
    private String countryCode;
    private String sourceUrl;
    private Boolean isActive;
    private String publishedAt;

    public NewsItemDTO() {}

    /** 前端展示用精简构造 */
    public NewsItemDTO(String title, String time, String tag, String severity) {
        this.title = title;
        this.time = time;
        this.tag = tag;
        this.severity = severity;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }

    public String getTime() { return time; }
    public void setTime(String time) { this.time = time; }

    public String getTag() { return tag; }
    public void setTag(String tag) { this.tag = tag; }

    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }

    public String getCountryCode() { return countryCode; }
    public void setCountryCode(String countryCode) { this.countryCode = countryCode; }

    public String getSourceUrl() { return sourceUrl; }
    public void setSourceUrl(String sourceUrl) { this.sourceUrl = sourceUrl; }

    public Boolean getIsActive() { return isActive; }
    public void setIsActive(Boolean isActive) { this.isActive = isActive; }

    public String getPublishedAt() { return publishedAt; }
    public void setPublishedAt(String publishedAt) { this.publishedAt = publishedAt; }
}
