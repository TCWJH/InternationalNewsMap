package com.mohong.newsmap.dto;

public class CountryLayerDTO {

    private String code;
    private String nameCn;
    private Long population;
    private Double gdpBillions;
    private Float riskScore;

    public CountryLayerDTO() {
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getNameCn() {
        return nameCn;
    }

    public void setNameCn(String nameCn) {
        this.nameCn = nameCn;
    }

    public Long getPopulation() {
        return population;
    }

    public void setPopulation(Long population) {
        this.population = population;
    }

    public Double getGdpBillions() {
        return gdpBillions;
    }

    public void setGdpBillions(Double gdpBillions) {
        this.gdpBillions = gdpBillions;
    }

    public Float getRiskScore() {
        return riskScore;
    }

    public void setRiskScore(Float riskScore) {
        this.riskScore = riskScore;
    }
}
