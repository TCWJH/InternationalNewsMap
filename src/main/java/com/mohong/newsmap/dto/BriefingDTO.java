package com.mohong.newsmap.dto;

import java.util.List;

/**
 * 每日简报：一屏看完「今天世界上发生了什么」。
 *
 * 字段含义：
 *  - highlights：今日看点（已做多样性约束，避免被同一话题刷屏）
 *  - sections：按主题分组的进展，用于快速扫读
 *  - signals：一两句话的数字摘要
 *  - newsIds：当日报道 id 列表，前端据此判断「已读/未读」（已读状态存在浏览器本地）
 */
public class BriefingDTO {

    /** yyyy-MM-dd */
    private String date;
    /** 数据截至时间 yyyy-MM-dd HH:mm */
    private String generatedAt;
    /** 历史日期的简报已冻结，内容不再变化 */
    private boolean frozen;
    /** 当日无任何报道 */
    private boolean empty;

    private Stats stats;
    private List<String> signals;
    private List<BriefingHighlightDTO> highlights;
    private List<BriefingSectionDTO> sections;
    private List<NewsStatisticsDTO.CountryNewsCount> countries;

    public String getDate() { return date; }
    public void setDate(String date) { this.date = date; }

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

    public List<BriefingHighlightDTO> getHighlights() { return highlights; }
    public void setHighlights(List<BriefingHighlightDTO> highlights) { this.highlights = highlights; }

    public List<BriefingSectionDTO> getSections() { return sections; }
    public void setSections(List<BriefingSectionDTO> sections) { this.sections = sections; }

    public List<NewsStatisticsDTO.CountryNewsCount> getCountries() { return countries; }
    public void setCountries(List<NewsStatisticsDTO.CountryNewsCount> countries) { this.countries = countries; }

    /** 当日数字概览 */
    public static class Stats {
        /** 当日抓到/发布的报道数 */
        private int newsCount;
        /** 当日有进展的事件数 */
        private int eventCount;
        /** 当日首次出现的新事件数 */
        private int newEventCount;
        /** 既有事件的新进展数 */
        private int updatedEventCount;
        /** 危急报道数 */
        private int critCount;
        /** 涉及国家/地区数 */
        private int countryCount;

        public int getNewsCount() { return newsCount; }
        public void setNewsCount(int newsCount) { this.newsCount = newsCount; }

        public int getEventCount() { return eventCount; }
        public void setEventCount(int eventCount) { this.eventCount = eventCount; }

        public int getNewEventCount() { return newEventCount; }
        public void setNewEventCount(int newEventCount) { this.newEventCount = newEventCount; }

        public int getUpdatedEventCount() { return updatedEventCount; }
        public void setUpdatedEventCount(int updatedEventCount) { this.updatedEventCount = updatedEventCount; }

        public int getCritCount() { return critCount; }
        public void setCritCount(int critCount) { this.critCount = critCount; }

        public int getCountryCount() { return countryCount; }
        public void setCountryCount(int countryCount) { this.countryCount = countryCount; }
    }
}
