package com.mohong.newsmap.controller;

import com.mohong.newsmap.dto.EventSummaryDTO;
import com.mohong.newsmap.dto.NewsItemDTO;
import com.mohong.newsmap.entity.NewsEvent;
import com.mohong.newsmap.entity.NewsItem;
import com.mohong.newsmap.repository.NewsEventRepository;
import com.mohong.newsmap.repository.NewsItemRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 事件脉络查询：把同一事件的后续报道串成一条链（树的第一层）。
 */
@RestController
@RequestMapping("/api/events")
public class EventController {

    private final NewsEventRepository eventRepository;
    private final NewsItemRepository newsItemRepository;

    public EventController(NewsEventRepository eventRepository,
                           NewsItemRepository newsItemRepository) {
        this.eventRepository = eventRepository;
        this.newsItemRepository = newsItemRepository;
    }

    /**
     * GET /api/events?days=14&limit=50
     * 活跃事件列表，按最近活动时间倒序。
     */
    @GetMapping
    public ResponseEntity<List<EventSummaryDTO>> list(
            @RequestParam(defaultValue = "14") int days,
            @RequestParam(defaultValue = "50") int limit) {

        LocalDateTime since = LocalDateTime.now().minusDays(Math.max(1, Math.min(days, 90)));
        List<NewsEvent> events = eventRepository.findActiveSince(since);
        int max = Math.max(1, Math.min(limit, 200));

        List<EventSummaryDTO> result = events.stream()
                // 同一时间窗内先按「最近活动」倒序；报道数作为次级排序依据
                .sorted(Comparator.comparing(NewsEvent::getLastSeen).reversed()
                        .thenComparing(Comparator.comparing(NewsEvent::getNewsCount).reversed()))
                .limit(max)
                .map(e -> toSummary(e, false))
                .collect(Collectors.toList());
        return ResponseEntity.ok(result);
    }

    /**
     * GET /api/events/{id}
     * 事件详情：含按时间升序排列的报道链（树结构的数据源）。
     */
    @GetMapping("/{id}")
    public ResponseEntity<EventSummaryDTO> detail(@PathVariable Long id) {
        return eventRepository.findById(id)
                .map(event -> {
                    EventSummaryDTO dto = toSummary(event, true);
                    List<NewsItem> items = newsItemRepository.findActiveByEventId(id);
                    dto.setNews(items.stream().map(this::toNewsDTO).collect(Collectors.toList()));
                    return ResponseEntity.ok(dto);
                })
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    private EventSummaryDTO toSummary(NewsEvent event, boolean withDetail) {
        EventSummaryDTO dto = new EventSummaryDTO();
        dto.setId(event.getId());
        dto.setTitle(event.getTitle());
        dto.setLatestTitle(event.getLatestTitle());
        dto.setTag(event.getTag());
        dto.setSeverity(event.getSeverity());
        dto.setCountryCode(event.getCountry().getCode());
        dto.setCountryName(event.getCountry().getNameCn());
        dto.setNewsCount(event.getNewsCount());
        dto.setFirstSeen(event.getFirstSeen() != null ? event.getFirstSeen().toString() : null);
        dto.setLastSeen(event.getLastSeen() != null ? event.getLastSeen().toString() : null);
        if (event.getFirstSeen() != null && event.getLastSeen() != null) {
            dto.setTrackedDays(ChronoUnit.DAYS.between(
                    event.getFirstSeen().toLocalDate(), event.getLastSeen().toLocalDate()) + 1);
        } else {
            dto.setTrackedDays(1L);
        }
        if (!withDetail) dto.setNews(null);
        return dto;
    }

    private NewsItemDTO toNewsDTO(NewsItem item) {
        NewsItemDTO dto = new NewsItemDTO(item.getTitle(), item.getTimeDesc(), item.getTag(), item.getSeverity());
        dto.setId(item.getId());
        dto.setSummary(item.getSummary());
        dto.setSourceUrl(item.getSourceUrl());
        dto.setCountryCode(item.getCountry().getCode());
        dto.setPublishedAt(item.getPublishedAt() != null ? item.getPublishedAt().toString() : null);
        dto.setIsActive(item.getIsActive());
        return dto;
    }
}
