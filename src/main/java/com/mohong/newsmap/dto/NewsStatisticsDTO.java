package com.mohong.newsmap.dto;

import java.util.List;
import java.util.Map;

/**
 * 新闻统计 DTO — 用于数据分析面板。
 */
public class NewsStatisticsDTO {

    private Integer totalNews;
    private Integer activeNews;
    private Map<String, Integer> tagDistribution;
    private Map<String, Integer> severityDistribution;
    private Map<String, Integer> continentDistribution;
    private List<CountryNewsCount> topCountries;

    public NewsStatisticsDTO() {}

    public Integer getTotalNews() { return totalNews; }
    public void setTotalNews(Integer totalNews) { this.totalNews = totalNews; }

    public Integer getActiveNews() { return activeNews; }
    public void setActiveNews(Integer activeNews) { this.activeNews = activeNews; }

    public Map<String, Integer> getTagDistribution() { return tagDistribution; }
    public void setTagDistribution(Map<String, Integer> tagDistribution) { this.tagDistribution = tagDistribution; }

    public Map<String, Integer> getSeverityDistribution() { return severityDistribution; }
    public void setSeverityDistribution(Map<String, Integer> severityDistribution) { this.severityDistribution = severityDistribution; }

    public Map<String, Integer> getContinentDistribution() { return continentDistribution; }
    public void setContinentDistribution(Map<String, Integer> continentDistribution) { this.continentDistribution = continentDistribution; }

    public List<CountryNewsCount> getTopCountries() { return topCountries; }
    public void setTopCountries(List<CountryNewsCount> topCountries) { this.topCountries = topCountries; }

    /**
     * 国家新闻计数条目
     */
    public static class CountryNewsCount {
        private String code;
        private String nameCn;
        private Integer count;

        public CountryNewsCount() {}

        public CountryNewsCount(String code, String nameCn, Integer count) {
            this.code = code;
            this.nameCn = nameCn;
            this.count = count;
        }

        public String getCode() { return code; }
        public void setCode(String code) { this.code = code; }

        public String getNameCn() { return nameCn; }
        public void setNameCn(String nameCn) { this.nameCn = nameCn; }

        public Integer getCount() { return count; }
        public void setCount(Integer count) { this.count = count; }
    }
}
