package com.mohong.newsmap.service;

/** RSS 条目的通用载体（直连、代理、GDELT 三条通道共用）；包私有便于单测 */
public record RssItem(String title, String link, String pubDate, String description) {}
