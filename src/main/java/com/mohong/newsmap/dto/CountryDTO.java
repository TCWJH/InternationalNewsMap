package com.mohong.newsmap.dto;

public class CountryDTO {

    private String code;
    private String nameCn;
    private String nameEn;
    private String continentCode;
    private String capitalCity;
    private Long population;
    private Double gdpBillions;
    private String flagEmoji;
    private Float riskScore;
    /** 是否为全球聚合流（并非真实国家），前端据此隐藏国旗/人口/GDP 等国家属性 */
    private boolean global;

    public CountryDTO() {}

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getNameCn() { return nameCn; }
    public void setNameCn(String nameCn) { this.nameCn = nameCn; }

    public String getNameEn() { return nameEn; }
    public void setNameEn(String nameEn) { this.nameEn = nameEn; }

    public String getContinentCode() { return continentCode; }
    public void setContinentCode(String continentCode) { this.continentCode = continentCode; }

    public String getCapitalCity() { return capitalCity; }
    public void setCapitalCity(String capitalCity) { this.capitalCity = capitalCity; }

    public Long getPopulation() { return population; }
    public void setPopulation(Long population) { this.population = population; }

    public Double getGdpBillions() { return gdpBillions; }
    public void setGdpBillions(Double gdpBillions) { this.gdpBillions = gdpBillions; }

    public String getFlagEmoji() { return flagEmoji; }
    public void setFlagEmoji(String flagEmoji) { this.flagEmoji = flagEmoji; }

    public Float getRiskScore() { return riskScore; }
    public void setRiskScore(Float riskScore) { this.riskScore = riskScore; }

    public boolean isGlobal() { return global; }
    public void setGlobal(boolean global) { this.global = global; }
}