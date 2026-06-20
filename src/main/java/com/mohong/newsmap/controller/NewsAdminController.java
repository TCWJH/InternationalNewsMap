package com.mohong.newsmap.controller;

import com.mohong.newsmap.dto.CreateNewsRequest;
import com.mohong.newsmap.dto.NewsItemDTO;
import com.mohong.newsmap.dto.UpdateNewsRequest;
import com.mohong.newsmap.service.NewsService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/news")
public class NewsAdminController {

    private final NewsService newsService;

    public NewsAdminController(NewsService newsService) {
        this.newsService = newsService;
    }

    @GetMapping
    public ResponseEntity<List<NewsItemDTO>> listAll() {
        return ResponseEntity.ok(newsService.getAllNewsForAdmin());
    }

    /**
     * 分页查询后台新闻
     * GET /api/admin/news/paged?page=0&size=20
     */
    @GetMapping("/paged")
    public ResponseEntity<Map<String, Object>> listPaged(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(newsService.getPaginatedNews(page, size));
    }

    @PostMapping
    public ResponseEntity<NewsItemDTO> create(@Valid @RequestBody CreateNewsRequest request) {
        return ResponseEntity.ok(newsService.createNews(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<NewsItemDTO> update(@PathVariable Long id, @Valid @RequestBody UpdateNewsRequest request) {
        return ResponseEntity.ok(newsService.updateNews(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        newsService.deleteNews(id);
        return ResponseEntity.ok().build();
    }
}
