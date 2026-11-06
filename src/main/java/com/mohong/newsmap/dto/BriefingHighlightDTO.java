package com.mohong.newsmap.dto;

import java.util.List;

/**
 * 简报里的一条事件。
 *
 * badge 语义：
 *  - NEW     今天首次出现的事件
 *  - UPDATE  既有事件今天有新进展
 *  - ONGOING 既有事件，今天只是延续（通常是最新一条报道时间较早）
 */
public class BriefingHighlightDTO {

    private Long eventId;
    private String title;
    private String latestTitle;
    private String tag;
    private String severity;
    private String countryCode;
    private String countryName;

    /** 当日报道数 */
    private int todayReports;
    /** 事件累计报道数 */
    private int totalReports;
    /** 已追踪天数 */
    private long trackedDays;
    private String badge;
    private double score;
    /** 当日报道 id（升序），前端用于已读判定与逐条打开 */
    private List<Long> newsIds;
    /** 当日最新一条报道的时间 */
    private String lastSeen;
    /** 一句话摘要：事件当日最新 3 条标题拼接，让简报从「目录」变成「可读段落」 */
    private String summary;
    /** 排序理由标注（危急/当日多条/追踪天数/新事件），解释为什么排在前面 */
    private List<String> reasons;

    public Long getEventId() { return eventId; }
    public void setEventId(Long eventId) { this.eventId = eventId; }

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

    public int getTodayReports() { return todayReports; }
    public void setTodayReports(int todayReports) { this.todayReports = todayReports; }

    public int getTotalReports() { return totalReports; }
    public void setTotalReports(int totalReports) { this.totalReports = totalReports; }

    public long getTrackedDays() { return trackedDays; }
    public void setTrackedDays(long trackedDays) { this.trackedDays = trackedDays; }

    public String getBadge() { return badge; }
    public void setBadge(String badge) { this.badge = badge; }

    public double getScore() { return score; }
    public void setScore(double score) { this.score = score; }

    public List<Long> getNewsIds() { return newsIds; }
    public void setNewsIds(List<Long> newsIds) { this.newsIds = newsIds; }

    public String getLastSeen() { return lastSeen; }
    public void setLastSeen(String lastSeen) { this.lastSeen = lastSeen; }

    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }

    public List<String> getReasons() { return reasons; }
    public void setReasons(List<String> reasons) { this.reasons = reasons; }
}
