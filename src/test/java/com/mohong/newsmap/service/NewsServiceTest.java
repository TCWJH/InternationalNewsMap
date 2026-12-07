package com.mohong.newsmap.service;

import com.mohong.newsmap.dto.CreateNewsRequest;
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
import org.springframework.transaction.TransactionStatus;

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
    @Mock private LLMService llmService;
    @Mock private org.springframework.transaction.PlatformTransactionManager txManager;

    private NewsService newsService;
    private Country testCountry;
    private NewsItem testNewsItem;

    @BeforeEach
    void setUp() {
        newsService = new NewsService(newsItemRepository, countryRepository, sseBroadcaster,
                eventClusterService, embeddingService, embeddingKnnClassifier, llmService, txManager);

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
        when(newsItemRepository.findActiveSince(any())).thenReturn(List.of(testNewsItem));
        when(countryRepository.findByCodeNotOrderBySortOrderAscIdAsc(Country.GLOBAL))
                .thenReturn(List.of(testCountry));

        Map<String, List<NewsItemDTO>> result = newsService.getAllNewsGroupedByCountry();

        assertNotNull(result);
        assertTrue(result.containsKey("CHINA"));
        assertEquals(1, result.get("CHINA").size());
        assertEquals("测试新闻标题", result.get("CHINA").get(0).getTitle());
        assertEquals("TECH", result.get("CHINA").get(0).getTag());
    }

    @Test
    void getAllNewsGroupedByCountry_respectsPerCountryLimit() {
        NewsItem a = newItem(1L, "A");
        NewsItem b = newItem(2L, "B");
        NewsItem c = newItem(3L, "C");
        when(newsItemRepository.findActiveSince(any())).thenReturn(List.of(a, b, c));
        when(countryRepository.findByCodeNotOrderBySortOrderAscIdAsc(Country.GLOBAL))
                .thenReturn(List.of(testCountry));

        Map<String, List<NewsItemDTO>> result = newsService.getAllNewsGroupedByCountry(7, 2);

        assertEquals(2, result.get("CHINA").size(), "单国条数上限应生效");
    }

    @Test
    void getAllNewsGroupedByCountry_fallsBackWhenWindowEmpty() {
        // 窗口内没有任何新闻的国家，回补它自己的最近几条，避免地图上整块国家消失
        when(newsItemRepository.findActiveSince(any())).thenReturn(List.of());
        when(countryRepository.findByCodeNotOrderBySortOrderAscIdAsc(Country.GLOBAL))
                .thenReturn(List.of(testCountry));
        when(newsItemRepository.findRecentByCountry(eq("CHINA"), any()))
                .thenReturn(List.of(testNewsItem));

        Map<String, List<NewsItemDTO>> result = newsService.getAllNewsGroupedByCountry(7, 30);

        assertTrue(result.containsKey("CHINA"));
        assertEquals(1, result.get("CHINA").size());
    }

    @Test
    void getNewsByIds_keepsInputOrderAndFiltersInactive() {
        NewsItem first = newItem(1L, "第一条");
        NewsItem second = newItem(2L, "第二条");
        NewsItem deleted = newItem(3L, "已删除");
        deleted.setIsActive(false);
        when(newsItemRepository.findAllById(anyList()))
                .thenReturn(List.of(second, first, deleted));

        List<NewsItemDTO> result = newsService.getNewsByIds(List.of(1L, 2L, 3L));

        assertEquals(2, result.size(), "软删的条目不应返回");
        assertEquals("第一条", result.get(0).getTitle(), "应按入参顺序返回");
        assertEquals("第二条", result.get(1).getTitle());
    }

    private NewsItem newItem(Long id, String title) {
        NewsItem item = new NewsItem();
        try {
            var idField = NewsItem.class.getDeclaredField("id");
            idField.setAccessible(true);
            idField.set(item, id);
        } catch (Exception e) {
            fail("设置 id 失败: " + e.getMessage());
        }
        item.setTitle(title);
        item.setTimeDesc("刚刚");
        item.setTag("TECH");
        item.setSeverity("STBL");
        item.setCountry(testCountry);
        item.setIsActive(true);
        return item;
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

    @Test
    void createNews_classifiesOutsideTransactionThenPersists() {
        TransactionStatus status = mock(TransactionStatus.class);
        when(txManager.getTransaction(any())).thenReturn(status);

        when(countryRepository.findByCode("CHINA")).thenReturn(Optional.of(testCountry));
        when(embeddingService.embed(anyString())).thenReturn(new float[]{0.1f, 0.2f});
        when(embeddingKnnClassifier.classify(anyString(), any())).thenReturn(Optional.empty());
        when(llmService.classifyTag(anyString(), any())).thenReturn(Optional.of("TECH"));
        when(newsItemRepository.save(any(NewsItem.class))).thenAnswer(inv -> {
            NewsItem it = inv.getArgument(0);
            var idField = NewsItem.class.getDeclaredField("id");
            idField.setAccessible(true);
            idField.set(it, 99L);
            return it;
        });

        CreateNewsRequest request = new CreateNewsRequest();
        request.setCountryCode("CHINA");
        request.setTitle("英伟达发布新一代 AI 芯片，算力提升三倍");

        NewsItemDTO dto = newsService.createNews(request);

        // 分类由 LLM 兜底得出，且落库确实走了事务模板
        assertEquals("TECH", dto.getTag());
        verify(llmService).classifyTag(anyString(), any());
        verify(txManager).getTransaction(any());
        verify(newsItemRepository).save(any(NewsItem.class));
    }
}
