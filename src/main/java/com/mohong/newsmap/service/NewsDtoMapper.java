package com.mohong.newsmap.service;

import com.mohong.newsmap.dto.NewsItemDTO;
import com.mohong.newsmap.entity.NewsItem;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * 新闻实体到 DTO 的映射器。
 *
 * 从 NewsService 抽出：前端展示（toDTO）与管理后台（toAdminDTO）两套装配规则集中在这里，
 * 避免读路径、写路径各自维护一份映射逻辑后逐渐漂移。
 *
 * 无状态、线程安全，由 NewsService 在构造时创建一份，共享给查询/统计/写入子服务。
 */
public class NewsDtoMapper {

    /** 前端展示用 DTO（含 id、sourceUrl 用于详情弹窗，向后兼容） */
    public NewsItemDTO toDTO(NewsItem item) {
        NewsItemDTO dto = new NewsItemDTO(
                item.getTitle(),
                relativeTimeDesc(item),
                item.getTag(),
                item.getSeverity()
        );
        dto.setId(item.getId());
        dto.setSummary(item.getSummary());
        dto.setSourceUrl(item.getSourceUrl());
        dto.setCountryCode(item.getCountry().getCode());
        dto.setPublishedAt(item.getPublishedAt() != null ? item.getPublishedAt().toString() : null);
        return dto;
    }

    /** 管理后台用 DTO（含 id、countryCode、sourceUrl） */
    public NewsItemDTO toAdminDTO(NewsItem item) {
        NewsItemDTO dto = new NewsItemDTO();
        dto.setId(item.getId());
        dto.setTitle(item.getTitle());
        dto.setSummary(item.getSummary());
        dto.setTime(relativeTimeDesc(item));
        dto.setTag(item.getTag());
        dto.setSeverity(item.getSeverity());
        dto.setCountryCode(item.getCountry().getCode());
        dto.setSourceUrl(item.getSourceUrl());
        dto.setIsActive(item.getIsActive());
        dto.setPublishedAt(item.getPublishedAt() != null ? item.getPublishedAt().toString() : null);
        return dto;
    }

    /**
     * 根据 publishedAt 动态计算"X分钟前/X小时前"等相对时间描述，
     * 替代入库时固化在 time_desc 字段里的静态快照，避免时间描述永久过期。
     */
    private static String relativeTimeDesc(NewsItem item) {
        LocalDateTime publishedAt = item.getPublishedAt();
        if (publishedAt == null) {
            return item.getTimeDesc() != null ? item.getTimeDesc() : "刚刚";
        }
        long minutes = ChronoUnit.MINUTES.between(publishedAt, LocalDateTime.now());
        if (minutes < 1) return "刚刚";
        if (minutes < 60) return minutes + "分钟前";
        long hours = minutes / 60;
        if (hours < 24) return hours + "小时前";
        long days = hours / 24;
        if (days < 30) return days + "天前";
        return publishedAt.toLocalDate().toString();
    }
}
