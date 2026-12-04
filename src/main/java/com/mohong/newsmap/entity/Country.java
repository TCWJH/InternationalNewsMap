package com.mohong.newsmap.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "country")
public class Country {

    /**
     * 全球聚合流的虚拟归属代码。
     *
     * <p>它<b>不是国家</b>：没有经纬度、不进国家列表/地图/图层，也不参与「国家分布」「国家关联度」统计。
     * 存在的唯一理由是让「推断不出主体国」的新闻有个可落库的归属（`country_id` 保持 NOT NULL，
     * 所有既有的 JOIN FETCH 与事件聚类路径不用改），从而把全球流与 21 个国家在数据层隔开。
     */
    public static final String GLOBAL = "GLOBAL";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "code", nullable = false, unique = true, length = 50)
    private String code;

    @Column(name = "name_cn", length = 100)
    private String nameCn;

    @Column(name = "name_en", length = 100)
    private String nameEn;

    @Column(name = "center_lng")
    private Double centerLng;

    @Column(name = "center_lat")
    private Double centerLat;

    @Column(name = "sort_order", nullable = false, columnDefinition = "integer default 0")
    private Integer sortOrder = 0;

    // === 扩展详情字段 ===

    @Column(name = "capital_city", length = 100)
    private String capitalCity;

    @Column(name = "population")
    private Long population;

    @Column(name = "gdp_billions")
    private Double gdpBillions;

    @Column(name = "flag_emoji", length = 10)
    private String flagEmoji;

    @Column(name = "risk_score", columnDefinition = "float default 0")
    private Float riskScore = 0f;

    @Column(name = "created_at", nullable = false, updatable = false, columnDefinition = "datetime(6) default CURRENT_TIMESTAMP(6)")
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false, columnDefinition = "datetime(6) default CURRENT_TIMESTAMP(6) on update CURRENT_TIMESTAMP(6)")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getNameCn() { return nameCn; }
    public void setNameCn(String nameCn) { this.nameCn = nameCn; }

    public String getNameEn() { return nameEn; }
    public void setNameEn(String nameEn) { this.nameEn = nameEn; }

    public Double getCenterLng() { return centerLng; }
    public void setCenterLng(Double centerLng) { this.centerLng = centerLng; }

    public Double getCenterLat() { return centerLat; }
    public void setCenterLat(Double centerLat) { this.centerLat = centerLat; }

    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }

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

    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}