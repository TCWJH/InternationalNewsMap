package com.mohong.newsmap.dto;

import java.util.List;

/**
 * 事件展示 DTO：列表用前段字段，详情额外带上 news（事件链，按时间升序）。
 */
public class EventSummaryDTO {

    private Long id;
    private String title;
    private String latestTitle;
    private String tag;
    private String severity;
    private String countryCode;
    private String countryName;
    private Integer newsCount;
    private String firstSeen;
    private String lastSeen;
    /** 已追踪天数（首报 → 最近报道，含首尾） */
    private Long trackedDays;
    /** 详情接口才填充：事件的报道链 */
    private List<NewsItemDTO> news;
    /**
     * 详情接口才填充：时间线的子主题分节。仅当事件内能分出 ≥2 个主题组时非空；
     * news 平铺列表保持完整（含所有成员），前端按 newsIds 分节渲染，向后兼容。
     */
    private List<EventSectionDTO> sections;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getLatestTitle() { return latestTitle; }
    public void setLatestTitle(String latestTitle) { this.latestTitle = latestTitle; }

    public String getTag() { return tag; }
    public void setTag(String tag) { this.tag = tag; }

    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }

    public String getCountryCode() { return countryCode; }
    public void setCountryCode(String countryCode) { this.countryCode = countryCode; }

    public String getCountryName() { return countryName; }
    public void setCountryName(String countryName) { this.countryName = countryName; }

    public Integer getNewsCount() { return newsCount; }
    public void setNewsCount(Integer newsCount) { this.newsCount = newsCount; }

    public String getFirstSeen() { return firstSeen; }
    public void setFirstSeen(String firstSeen) { this.firstSeen = firstSeen; }

    public String getLastSeen() { return lastSeen; }
    public void setLastSeen(String lastSeen) { this.lastSeen = lastSeen; }

    public Long getTrackedDays() { return trackedDays; }
    public void setTrackedDays(Long trackedDays) { this.trackedDays = trackedDays; }

    public List<NewsItemDTO> getNews() { return news; }
    public void setNews(List<NewsItemDTO> news) { this.news = news; }

    public List<EventSectionDTO> getSections() { return sections; }
    public void setSections(List<EventSectionDTO> sections) { this.sections = sections; }
}
