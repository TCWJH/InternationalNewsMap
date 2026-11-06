package com.mohong.newsmap.dto;

import java.util.List;

/**
 * 简报主题分组：按标签聚合当日的推进情况。
 */
public class BriefingSectionDTO {

    private String tag;
    /** 该主题当日事件数 */
    private int eventCount;
    /** 该主题当日报道数 */
    private int newsCount;
    private List<BriefingHighlightDTO> events;

    public String getTag() { return tag; }
    public void setTag(String tag) { this.tag = tag; }

    public int getEventCount() { return eventCount; }
    public void setEventCount(int eventCount) { this.eventCount = eventCount; }

    public int getNewsCount() { return newsCount; }
    public void setNewsCount(int newsCount) { this.newsCount = newsCount; }

    public List<BriefingHighlightDTO> getEvents() { return events; }
    public void setEvents(List<BriefingHighlightDTO> events) { this.events = events; }
}
