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

        public TrendPoint() {
        }

        public TrendPoint(String date) {
            this.date = date;
            this.totalCount = 0;
            this.techCount = 0;
            this.economyCount = 0;
            this.energyCount = 0;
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

        public void recalcTotal() {
            this.totalCount = (techCount != null ? techCount : 0)
                    + (economyCount != null ? economyCount : 0)
                    + (energyCount != null ? energyCount : 0);
        }
    }
}
