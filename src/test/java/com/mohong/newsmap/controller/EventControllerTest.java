package com.mohong.newsmap.controller;

import com.mohong.newsmap.entity.Country;
import com.mohong.newsmap.entity.NewsEvent;
import com.mohong.newsmap.entity.NewsItem;
import com.mohong.newsmap.repository.NewsEventRepository;
import com.mohong.newsmap.repository.NewsItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.lang.reflect.Field;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * EventController 层测试（standalone MockMvc + Mockito）。
 *
 * <p>事件实体与新闻实体的 id 没有 setter，用反射写入私有字段。
 */
@ExtendWith(MockitoExtension.class)
class EventControllerTest {

    @Mock
    private NewsEventRepository eventRepository;

    @Mock
    private NewsItemRepository newsItemRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new EventController(eventRepository, newsItemRepository))
                .build();
    }

    @Test
    @DisplayName("GET /api/events：无事件时返回空数组")
    void listReturnsEmptyArray() throws Exception {
        when(eventRepository.findActiveSinceWithCountry(any(LocalDateTime.class))).thenReturn(List.of());

        mockMvc.perform(get("/api/events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("GET /api/events：按 lastSeen 倒序输出摘要")
    void listSortsByLastSeenDesc() throws Exception {
        NewsEvent older = event(1L, "older event", LocalDateTime.now().minusHours(2), 2);
        NewsEvent newer = event(2L, "newer event", LocalDateTime.now(), 5);
        when(eventRepository.findActiveSinceWithCountry(any(LocalDateTime.class)))
                .thenReturn(List.of(older, newer));

        mockMvc.perform(get("/api/events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(2))
                .andExpect(jsonPath("$[0].title").value("newer event"))
                .andExpect(jsonPath("$[0].countryCode").value("CN"))
                .andExpect(jsonPath("$[1].id").value(1));
    }

    @Test
    @DisplayName("GET /api/events/{id}：事件不存在返回 404")
    void detailReturnsNotFound() throws Exception {
        when(eventRepository.findWithCountryById(99L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/events/99"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/events/{id}：返回事件详情与报道链")
    void detailReturnsEventWithNews() throws Exception {
        NewsEvent event = event(1L, "event", LocalDateTime.now(), 2);
        when(eventRepository.findWithCountryById(1L)).thenReturn(Optional.of(event));
        when(newsItemRepository.findActiveByEventId(1L))
                .thenReturn(List.of(news(101L, "first report"), news(102L, "second report")));

        mockMvc.perform(get("/api/events/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.title").value("event"))
                .andExpect(jsonPath("$.news.length()").value(2))
                .andExpect(jsonPath("$.news[0].title").value("first report"))
                .andExpect(jsonPath("$.news[0].countryCode").value("CN"));
    }

    // ============ helpers ============

    private static Country country() {
        Country country = new Country();
        country.setCode("CN");
        country.setNameCn("中国");
        return country;
    }

    private static NewsEvent event(Long id, String title, LocalDateTime lastSeen, int newsCount) throws Exception {
        NewsEvent event = new NewsEvent();
        setField(event, "id", id);
        event.setCountry(country());
        event.setTitle(title);
        event.setLatestTitle(title);
        event.setTag("POLITICS");
        event.setSeverity("WARN");
        event.setNewsCount(newsCount);
        event.setFirstSeen(lastSeen.minusDays(2));
        event.setLastSeen(lastSeen);
        return event;
    }

    private static NewsItem news(Long id, String title) throws Exception {
        NewsItem item = new NewsItem();
        setField(item, "id", id);
        item.setCountry(country());
        item.setTitle(title);
        item.setSummary("summary of " + title);
        item.setTimeDesc("2小时前");
        item.setTag("POLITICS");
        item.setSeverity("WARN");
        item.setSourceUrl("https://example.com/" + id);
        item.setPublishedAt(LocalDateTime.of(2025, 6, 1, 8, 0));
        item.setIsActive(true);
        return item;
    }

    private static void setField(Object target, String fieldName, Object value) throws Exception {
        Class<?> type = target.getClass();
        while (type != null) {
            try {
                Field field = type.getDeclaredField(fieldName);
                field.setAccessible(true);
                field.set(target, value);
                return;
            } catch (NoSuchFieldException e) {
                type = type.getSuperclass();
            }
        }
        throw new NoSuchFieldException(fieldName);
    }
}
