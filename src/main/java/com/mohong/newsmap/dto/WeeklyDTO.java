package com.mohong.newsmap.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 周报 DTO：一个报告周期（周一~周日）的世界动向汇总。
 * 结构与 DailyBriefingDTO 呼应，但统计粒度是一周并带环比。
 */
public class WeeklyDTO {

    private String weekStart;     // 周一，yyyy-MM-dd
    private String weekEnd;       // 周日
    private String generatedAt;   // 数据截至时间
    private boolean frozen;       // 报告周期是否已结束（冻结后不再变化）
    private boolean empty;        // 该周期无数据

    private Stats stats;
    private List<String> signals;             // 一句话信号
    private String narrative;                 // LLM 综述（LLM 不可用时为 null，前端退回 signals）
    private List<DayPoint> dailyTrend;        // 7 天报道量
    private List<TagCount> tagDistribution;   // 主题分布
    private List<TopEvent> topEvents;         // 本周 Top 事件
    private List<CountryCount> topCountries;  // 区域热度 Top 10

    /** 核心数字与环比 */
    public static class Stats {
        private int newsCount;
        private int eventCount;       // 本周有报道推进的事件数
        private int newEventCount;    // 本周新起的事件数
        private int critCount;
        private int warnCount;
        private int countryCount;
        private int prevNewsCount;    // 上周报道数（环比）
        private int prevCritCount;

        public int getNewsCount() { return newsCount; }
        public void setNewsCount(int newsCount) { this.newsCount = newsCount; }
        public int getEventCount() { return eventCount; }
        public void setEventCount(int eventCount) { this.eventCount = eventCount; }
        public int getNewEventCount() { return newEventCount; }
        public void setNewEventCount(int newEventCount) { this.newEventCount = newEventCount; }
        public int getCritCount() { return critCount; }
        public void setCritCount(int critCount) { this.critCount = critCount; }
        public int getWarnCount() { return warnCount; }
        public void setWarnCount(int warnCount) { this.warnCount = warnCount; }
        public int getCountryCount() { return countryCount; }
        public void setCountryCount(int countryCount) { this.countryCount = countryCount; }
        public int getPrevNewsCount() { return prevNewsCount; }
        public void setPrevNewsCount(int prevNewsCount) { this.prevNewsCount = prevNewsCount; }
        public int getPrevCritCount() { return prevCritCount; }
        public void setPrevCritCount(int prevCritCount) { this.prevCritCount = prevCritCount; }
    }

    public static class DayPoint {
        private String date;
        private int count;

        public DayPoint() { }
        public DayPoint(String date, int count) { this.date = date; this.count = count; }
        public String getDate() { return date; }
        public int getCount() { return count; }
    }

    public static class TagCount {
        private String tag;
        private String label;
        private int count;

        public TagCount() { }
        public TagCount(String tag, String label, int count) { this.tag = tag; this.label = label; this.count = count; }
        public String getTag() { return tag; }
        public String getLabel() { return label; }
        public int getCount() { return count; }
    }

    public static class TopEvent {
        private Long eventId;
        private Long latestNewsId;  // 事件内最新报道的 news id（前端点击跳详情用，勿拿 eventId 当 newsId）
        private String title;
        private String tag;
        private String severity;
        private String countryName;
        private int newsCount;
        private int days;           // 跨度天数（首报→末报）
        private String lastSeen;

        public Long getEventId() { return eventId; }
        public void setEventId(Long eventId) { this.eventId = eventId; }
        public Long getLatestNewsId() { return latestNewsId; }
        public void setLatestNewsId(Long latestNewsId) { this.latestNewsId = latestNewsId; }
        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public String getTag() { return tag; }
        public void setTag(String tag) { this.tag = tag; }
        public String getSeverity() { return severity; }
        public void setSeverity(String severity) { this.severity = severity; }
        public String getCountryName() { return countryName; }
        public void setCountryName(String countryName) { this.countryName = countryName; }
        public int getNewsCount() { return newsCount; }
        public void setNewsCount(int newsCount) { this.newsCount = newsCount; }
        public int getDays() { return days; }
        public void setDays(int days) { this.days = days; }
        public String getLastSeen() { return lastSeen; }
        public void setLastSeen(String lastSeen) { this.lastSeen = lastSeen; }
    }

    public static class CountryCount {
        private String code;
        private String nameCn;
        private int count;
        private int prevCount;      // 上周同国报道数（环比）

        public CountryCount() { }
        public CountryCount(String code, String nameCn, int count, int prevCount) {
            this.code = code; this.nameCn = nameCn; this.count = count; this.prevCount = prevCount;
        }
        public String getCode() { return code; }
        public String getNameCn() { return nameCn; }
        public int getCount() { return count; }
        public int getPrevCount() { return prevCount; }
    }

    public String getWeekStart() { return weekStart; }
    public void setWeekStart(String weekStart) { this.weekStart = weekStart; }
    public String getWeekEnd() { return weekEnd; }
    public void setWeekEnd(String weekEnd) { this.weekEnd = weekEnd; }
    public String getGeneratedAt() { return generatedAt; }
    public void setGeneratedAt(String generatedAt) { this.generatedAt = generatedAt; }
    public boolean isFrozen() { return frozen; }
    public void setFrozen(boolean frozen) { this.frozen = frozen; }
    public boolean isEmpty() { return empty; }
    public void setEmpty(boolean empty) { this.empty = empty; }
    public Stats getStats() { return stats; }
    public void setStats(Stats stats) { this.stats = stats; }
    public List<String> getSignals() { return signals; }
    public void setSignals(List<String> signals) { this.signals = signals; }
    public String getNarrative() { return narrative; }
    public void setNarrative(String narrative) { this.narrative = narrative; }
    public List<DayPoint> getDailyTrend() { return dailyTrend; }
    public void setDailyTrend(List<DayPoint> dailyTrend) { this.dailyTrend = dailyTrend; }
    public List<TagCount> getTagDistribution() { return tagDistribution; }
    public void setTagDistribution(List<TagCount> tagDistribution) { this.tagDistribution = tagDistribution; }
    public List<TopEvent> getTopEvents() { return topEvents; }
    public void setTopEvents(List<TopEvent> topEvents) { this.topEvents = topEvents; }
    public List<CountryCount> getTopCountries() { return topCountries; }
    public void setTopCountries(List<CountryCount> topCountries) { this.topCountries = topCountries; }
}
