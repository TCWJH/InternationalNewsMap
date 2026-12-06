package com.mohong.newsmap.service;

/** GDELT world 条目 + 发稿国（包私有静态，便于单测） */
public record WorldItem(RssItem item, String sourceCountry) {}
