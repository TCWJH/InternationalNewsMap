package com.mohong.newsmap.dto;

import java.util.ArrayList;
import java.util.List;

public class NewsTrendDTO {

    private List<TrendPoint> trendPoints = new ArrayList<>();

    public List<TrendPoint> getTrendPoints() {
        return trendPoints;
    }

    public void setTrendPoints(List<TrendPoint> trendPoints) {
        this.trendPoints = trendPoints;
    }

    public static class TrendPoint {

        private String date;
        private Integer totalCount;
        private Integer techCount;
        private Integer economyCount;
        private Integer energyCount;
        private Integer politicsCount;
        private Integer healthCount;
        private Integer defenseCount;
        private Integer disasterCount;
        private Integer justiceCount;
        private Integer sportsCount;
        private Integer entertainmentCount;
        private Integer generalCount;

        public TrendPoint() {
        }

        public TrendPoint(String date) {
            this.date = date;
            this.totalCount = 0;
            this.techCount = 0;
            this.economyCount = 0;
            this.energyCount = 0;
            this.politicsCount = 0;
            this.healthCount = 0;
            this.defenseCount = 0;
            this.disasterCount = 0;
            this.justiceCount = 0;
            this.sportsCount = 0;
            this.entertainmentCount = 0;
            this.generalCount = 0;
        }

        public String getDate() {
            return date;
        }

        public void setDate(String date) {
            this.date = date;
        }

        public Integer getTotalCount() {
            return totalCount;
        }

        public void setTotalCount(Integer totalCount) {
            this.totalCount = totalCount;
        }

        public Integer getTechCount() {
            return techCount;
        }

        public void setTechCount(Integer techCount) {
            this.techCount = techCount;
        }

        public Integer getEconomyCount() {
            return economyCount;
        }

        public void setEconomyCount(Integer economyCount) {
            this.economyCount = economyCount;
        }

        public Integer getEnergyCount() {
            return energyCount;
        }

        public void setEnergyCount(Integer energyCount) {
            this.energyCount = energyCount;
        }

        public Integer getPoliticsCount() {
            return politicsCount;
        }

        public void setPoliticsCount(Integer politicsCount) {
            this.politicsCount = politicsCount;
        }

        public Integer getHealthCount() {
            return healthCount;
        }

        public void setHealthCount(Integer healthCount) {
            this.healthCount = healthCount;
        }

        public Integer getDefenseCount() {
            return defenseCount;
        }

        public void setDefenseCount(Integer defenseCount) {
            this.defenseCount = defenseCount;
        }

        public Integer getDisasterCount() {
            return disasterCount;
        }

        public void setDisasterCount(Integer disasterCount) {
            this.disasterCount = disasterCount;
        }

        public Integer getJusticeCount() {
            return justiceCount;
        }

        public void setJusticeCount(Integer justiceCount) {
            this.justiceCount = justiceCount;
        }

        public Integer getSportsCount() {
            return sportsCount;
        }

        public void setSportsCount(Integer sportsCount) {
            this.sportsCount = sportsCount;
        }

        public Integer getEntertainmentCount() {
            return entertainmentCount;
        }

        public void setEntertainmentCount(Integer entertainmentCount) {
            this.entertainmentCount = entertainmentCount;
        }

        public Integer getGeneralCount() {
            return generalCount;
        }

        public void setGeneralCount(Integer generalCount) {
            this.generalCount = generalCount;
        }

        public void recalcTotal() {
            this.totalCount = (techCount != null ? techCount : 0)
                    + (economyCount != null ? economyCount : 0)
                    + (energyCount != null ? energyCount : 0)
                    + (politicsCount != null ? politicsCount : 0)
                    + (healthCount != null ? healthCount : 0)
                    + (defenseCount != null ? defenseCount : 0)
                    + (disasterCount != null ? disasterCount : 0)
                    + (justiceCount != null ? justiceCount : 0)
                    + (sportsCount != null ? sportsCount : 0)
                    + (entertainmentCount != null ? entertainmentCount : 0)
                    + (generalCount != null ? generalCount : 0);
        }
    }
}
