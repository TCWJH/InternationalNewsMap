package com.mohong.newsmap.controller;

import com.mohong.newsmap.entity.UserBookmark;
import com.mohong.newsmap.repository.UserBookmarkRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 收藏同步 API（全部需要登录）：
 * GET    /api/bookmarks              当前用户收藏的新闻 id 列表（数字数组）
 * POST   /api/bookmarks/{newsId}     收藏一条新闻（幂等）
 * DELETE /api/bookmarks/{newsId}     取消收藏（幂等）
 */
@RestController
@RequestMapping("/api/bookmarks")
public class BookmarkController {

    private final UserBookmarkRepository bookmarkRepository;

    public BookmarkController(UserBookmarkRepository bookmarkRepository) {
        this.bookmarkRepository = bookmarkRepository;
    }

    private ResponseEntity<?> unauthorized() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "请先登录"));
    }

    private boolean notLoggedIn(Authentication auth) {
        return auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal());
    }

    @GetMapping
    public ResponseEntity<?> list(Authentication auth) {
        if (notLoggedIn(auth)) return unauthorized();
        List<Long> ids = bookmarkRepository.findByUsernameOrderByCreatedAtDesc(auth.getName())
                .stream().map(UserBookmark::getNewsId).toList();
        return ResponseEntity.ok(ids);
    }

    @PostMapping("/{newsId}")
    @Transactional
    public ResponseEntity<?> add(Authentication auth, @PathVariable Long newsId) {
        if (notLoggedIn(auth)) return unauthorized();
        String username = auth.getName();
        if (bookmarkRepository.findByUsernameAndNewsId(username, newsId).isEmpty()) {
            UserBookmark bm = new UserBookmark();
            bm.setUsername(username);
            bm.setNewsId(newsId);
            bookmarkRepository.save(bm);
        }
        return ResponseEntity.ok(Map.of("success", true));
    }

    @DeleteMapping("/{newsId}")
    @Transactional
    public ResponseEntity<?> remove(Authentication auth, @PathVariable Long newsId) {
        if (notLoggedIn(auth)) return unauthorized();
        bookmarkRepository.deleteByUsernameAndNewsId(auth.getName(), newsId);
        return ResponseEntity.ok(Map.of("success", true));
    }
}
