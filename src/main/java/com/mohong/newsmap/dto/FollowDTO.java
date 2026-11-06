package com.mohong.newsmap.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 关注订阅条目（面向前端）。
 * newsIds 是 lastSeenAt 之后的新增报道 id，供未读提示与点击直达。
 */
public class FollowDTO {

    private Long id;
    private String type;        // COUNTRY / TAG / EVENT
    private String targetValue; // 国家代码 / 标签名 / 事件 id 字符串
    private String label;       // 展示名：国家中文名 / 主题中文名 / 事件最新标题
    private long newCount;      // 未读进展条数
    private List<Long> newsIds; // 未读进展对应的报道 id（新→旧，最多 20 条）
    private LocalDateTime createdAt;
    private LocalDateTime lastSeenAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getTargetValue() { return targetValue; }
    public void setTargetValue(String targetValue) { this.targetValue = targetValue; }
    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }
    public long getNewCount() { return newCount; }
    public void setNewCount(long newCount) { this.newCount = newCount; }
    public List<Long> getNewsIds() { return newsIds; }
    public void setNewsIds(List<Long> newsIds) { this.newsIds = newsIds; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getLastSeenAt() { return lastSeenAt; }
    public void setLastSeenAt(LocalDateTime lastSeenAt) { this.lastSeenAt = lastSeenAt; }
}
