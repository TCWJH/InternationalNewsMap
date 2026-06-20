package com.mohong.newsmap.dto;

public class ContinentDTO {

    private String code;
    private String nameCn;
    private String nameEn;
    private Double centerLng;
    private Double centerLat;
    private Double zoomLevel;

    public ContinentDTO() {}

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

    public Double getZoomLevel() { return zoomLevel; }
    public void setZoomLevel(Double zoomLevel) { this.zoomLevel = zoomLevel; }
}