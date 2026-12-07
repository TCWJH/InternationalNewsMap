package com.mohong.newsmap.controller;

import com.mohong.newsmap.config.SseBroadcaster;
import com.mohong.newsmap.dto.CountryCorrelationDTO;
import com.mohong.newsmap.dto.NewsItemDTO;
import com.mohong.newsmap.dto.NewsStatisticsDTO;
import com.mohong.newsmap.dto.NewsTrendDTO;
import com.mohong.newsmap.service.NewsService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/news")
public class NewsController {

    private final NewsService newsService;
    private final SseBroadcaster sseBroadcaster;

    public NewsController(NewsService newsService, SseBroadcaster sseBroadcaster) {
        this.newsService = newsService;
        this.sseBroadcaster = sseBroadcaster;
    }

    /**
     * GET /api/news?days=7&perCountry=30
     * 首页地图数据：只返回最近 days 天、每国最多 perCountry 条（时间窗下发，避免整表传输）。
     */
    @GetMapping
    public ResponseEntity<Map<String, List<NewsItemDTO>>> getAllNews(
            @RequestParam(defaultValue = "7") int days,
            @RequestParam(defaultValue = "30") int perCountry) {
        return ResponseEntity.ok(newsService.getAllNewsGroupedByCountry(days, perCountry));
    }

    /**
     * GET /api/news/by-ids?ids=1,2,3
     * 按 id 批量取新闻（收藏中心用）：收藏的时间可能早于首页时间窗，不能依赖窗口数据。
     */
    @GetMapping("/by-ids")
    public ResponseEntity<List<NewsItemDTO>> getNewsByIds(@RequestParam List<Long> ids) {
        return ResponseEntity.ok(newsService.getNewsByIds(ids));
    }

    /**
     * 分页查询新闻
     * GET /api/news/paged?page=0&size=20
     */
    @GetMapping("/paged")
    public ResponseEntity<Map<String, Object>> getPaginatedNews(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(newsService.getPaginatedNews(page, size));
    }

    @GetMapping("/{countryCode}")
    public ResponseEntity<List<NewsItemDTO>> getNewsByCountry(
            @PathVariable String countryCode,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) String severity) {

        List<NewsItemDTO> news;
        if (tag != null) {
            news = newsService.getNewsByCountryAndTag(countryCode, tag);
        } else if (severity != null) {
            news = newsService.getNewsByCountryAndSeverity(countryCode, severity);
        } else {
            news = newsService.getNewsByCountry(countryCode);
        }

        return ResponseEntity.ok(news);
    }

    /**
     * SSE 实时推送端点。
     * 前端通过 EventSource 连接此端点，当新闻数据变更时自动收到推送通知。
     */
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamNews() {
        return sseBroadcaster.createEmitter();
    }

    /**
     * GET /api/news/item/{id}
     * 获取单条新闻详情（含来源链接）。
     */
    @GetMapping("/item/{id}")
    public ResponseEntity<NewsItemDTO> getNewsItem(@PathVariable Long id) {
        NewsItemDTO dto = newsService.getNewsById(id);
        if (dto != null) {
            return ResponseEntity.ok(dto);
        }
        return ResponseEntity.notFound().build();
    }

    /**
     * GET /api/news/search?keyword=xxx
     * 全局关键词搜索。
     */
    @GetMapping("/search")
    public ResponseEntity<List<NewsItemDTO>> searchNews(@RequestParam String keyword) {
        return ResponseEntity.ok(newsService.searchNews(keyword));
    }

    /**
     * GET /api/news/statistics
     * 获取新闻统计数据（标签/严重度/大洲分布 + Top 国家）。
     */
    @GetMapping("/statistics")
    public ResponseEntity<NewsStatisticsDTO> getStatistics() {
        return ResponseEntity.ok(newsService.getNewsStatistics());
    }

    /**
     * GET /api/news/trends?days=7&countryCode=xxx
     * 获取新闻趋势数据（按日期+标签聚合）。
     */
    @GetMapping("/trends")
    public ResponseEntity<NewsTrendDTO> getTrends(
            @RequestParam(defaultValue = "7") Integer days,
            @RequestParam(required = false) String countryCode) {
        return ResponseEntity.ok(newsService.getNewsTrends(days, countryCode));
    }

    /**
     * GET /api/news/correlations
     * 获取国家间新闻共现关联数据。
     */
    @GetMapping("/correlations")
    public ResponseEntity<List<CountryCorrelationDTO>> getCorrelations() {
        return ResponseEntity.ok(newsService.getCountryCorrelations(30));
    }

    /**
     * GET /api/news/history?date=2024-01-15
     * 获取某日期之前的所有活跃新闻（历史回放）。
     */
    @GetMapping("/history")
    public ResponseEntity<Map<String, List<NewsItemDTO>>> getHistory(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(newsService.getNewsHistory(date));
    }
}