package com.mohong.newsmap.dto;

import java.util.List;

/**
 * 事件时间线的子主题分节。label 为空表示「其他进展」收容节（无法命名的零散成员）。
 */
public class EventSectionDTO {

    /** 节标题（组内区分词，如 "ALASKA · SENATE"）；null 表示收容零散成员的「其他进展」 */
    private String label;
    /** 该节成员 id（按时间升序），是平铺 news 列表的子集 */
    private List<Long> newsIds;

    public EventSectionDTO() { }

    public EventSectionDTO(String label, List<Long> newsIds) {
        this.label = label;
        this.newsIds = newsIds;
    }

    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }

    public List<Long> getNewsIds() { return newsIds; }
    public void setNewsIds(List<Long> newsIds) { this.newsIds = newsIds; }
}
