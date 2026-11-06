package com.mohong.newsmap.service;

import com.mohong.newsmap.dto.NewsItemDTO;
import com.mohong.newsmap.entity.Country;
import com.mohong.newsmap.entity.NewsItem;
import com.mohong.newsmap.repository.CountryRepository;
import com.mohong.newsmap.repository.NewsItemRepository;
import com.mohong.newsmap.config.SseBroadcaster;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NewsServiceTest {

    @Mock private NewsItemRepository newsItemRepository;
    @Mock private CountryRepository countryRepository;
    @Mock private SseBroadcaster sseBroadcaster;
    @Mock private EventClusterService eventClusterService;
    @Mock private EmbeddingService embeddingService;
    @Mock private EmbeddingKnnClassifier embeddingKnnClassifier;

    private NewsService newsService;
    private Country testCountry;
    private NewsItem testNewsItem;

    @BeforeEach
    void setUp() {
        newsService = new NewsService(newsItemRepository, countryRepository, sseBroadcaster,
                eventClusterService, embeddingService, embeddingKnnClassifier);

        testCountry = new Country();
        testCountry.setCode("CHINA");

        testNewsItem = new NewsItem();
        // id 无公共 setter，需通过反射设置
        try {
            var idField = NewsItem.class.getDeclaredField("id");
            idField.setAccessible(true);
            idField.set(testNewsItem, 1L);
        } catch (Exception e) { fail("设置 id 失败: " + e.getMessage()); }
        testNewsItem.setTitle("测试新闻标题");
        testNewsItem.setTimeDesc("10分钟前");
        testNewsItem.setTag("TECH");
        testNewsItem.setSeverity("CRIT");
        testNewsItem.setCountry(testCountry);
        testNewsItem.setIsActive(true);
    }

    @Test
    void getAllNewsGroupedByCountry_returnsGroupedMap() {
        when(newsItemRepository.findAllActive()).thenReturn(Arrays.asList(testNewsItem));

        Map<String, List<NewsItemDTO>> result = newsService.getAllNewsGroupedByCountry();

        assertNotNull(result);
        assertTrue(result.containsKey("CHINA"));
        assertEquals(1, result.get("CHINA").size());
        assertEquals("测试新闻标题", result.get("CHINA").get(0).getTitle());
        assertEquals("TECH", result.get("CHINA").get(0).getTag());
    }

    @Test
    void getNewsByCountry_returnsMatchingNews() {
        when(newsItemRepository.findActiveByCountryCode("CHINA"))
                .thenReturn(Arrays.asList(testNewsItem));

        List<NewsItemDTO> result = newsService.getNewsByCountry("china");

        assertEquals(1, result.size());
        assertEquals("测试新闻标题", result.get(0).getTitle());
    }

    @Test
    void deleteNews_setsIsActiveFalse() {
        when(newsItemRepository.findById(1L)).thenReturn(Optional.of(testNewsItem));
        when(newsItemRepository.save(any(NewsItem.class))).thenReturn(testNewsItem);

        newsService.deleteNews(1L);

        assertFalse(testNewsItem.getIsActive());
        verify(sseBroadcaster).broadcastNewsUpdate("deleted:1");
    }

    @Test
    void deleteNews_throwsWhenNotFound() {
        when(newsItemRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> newsService.deleteNews(999L));
    }
}
