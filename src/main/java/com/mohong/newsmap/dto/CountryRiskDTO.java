package com.mohong.newsmap.dto;

/**
 * 国家风险地图 DTO — 用于热力图渲染。
 */
public class CountryRiskDTO {

    private String code;
    private String nameCn;
    private String nameEn;
    private Float riskScore;
    private Integer newsCount;
    private Integer critCount;
    private Integer warnCount;
    private String continentCode;

    public CountryRiskDTO() {}

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getNameCn() { return nameCn; }
    public void setNameCn(String nameCn) { this.nameCn = nameCn; }

    public String getNameEn() { return nameEn; }
    public void setNameEn(String nameEn) { this.nameEn = nameEn; }

    public Float getRiskScore() { return riskScore; }
    public void setRiskScore(Float riskScore) { this.riskScore = riskScore; }

    public Integer getNewsCount() { return newsCount; }
    public void setNewsCount(Integer newsCount) { this.newsCount = newsCount; }

    public Integer getCritCount() { return critCount; }
    public void setCritCount(Integer critCount) { this.critCount = critCount; }

    public Integer getWarnCount() { return warnCount; }
    public void setWarnCount(Integer warnCount) { this.warnCount = warnCount; }

    public String getContinentCode() { return continentCode; }
    public void setContinentCode(String continentCode) { this.continentCode = continentCode; }
}
