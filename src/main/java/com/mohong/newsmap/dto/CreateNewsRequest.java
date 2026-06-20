package com.mohong.newsmap.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 创建新闻的请求体。
 */
public class CreateNewsRequest {

    @NotBlank(message = "国家代码不能为空")
    @Size(max = 50, message = "国家代码长度不能超过50")
    private String countryCode;

    @NotBlank(message = "标题不能为空")
    @Size(max = 500, message = "标题长度不能超过500")
    private String title;

    @Size(max = 100, message = "时间描述长度不能超过100")
    private String timeDesc;

    @NotBlank(message = "标签不能为空")
    @Pattern(regexp = "(?i)TECH|ECONOMY|ENERGY", message = "标签必须是 TECH/ECONOMY/ENERGY 之一")
    private String tag;

    @Pattern(regexp = "(?i)CRIT|WARN|STBL", message = "严重度必须是 CRIT/WARN/STBL 之一")
    private String severity;

    @Size(max = 1000, message = "来源URL长度不能超过1000")
    private String sourceUrl;

    public String getCountryCode() { return countryCode; }
    public void setCountryCode(String countryCode) { this.countryCode = countryCode; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getTimeDesc() { return timeDesc; }
    public void setTimeDesc(String timeDesc) { this.timeDesc = timeDesc; }

    public String getTag() { return tag; }
    public void setTag(String tag) { this.tag = tag; }

    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }

    public String getSourceUrl() { return sourceUrl; }
    public void setSourceUrl(String sourceUrl) { this.sourceUrl = sourceUrl; }
}
