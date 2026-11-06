package com.mohong.newsmap.controller;

import com.mohong.newsmap.dto.FollowDTO;
import com.mohong.newsmap.service.FollowService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 关注订阅 API（全部需要登录）：
 * GET    /api/follows            订阅列表（含未读进展数）
 * POST   /api/follows            新增订阅 {type, targetValue}
 * DELETE /api/follows/{id}       取消订阅
 * POST   /api/follows/{id}/seen  推进单条订阅的已读时间
 * POST   /api/follows/seen-all   全部标记已读
 */
@RestController
@RequestMapping("/api/follows")
public class FollowController {

    private final FollowService followService;

    public FollowController(FollowService followService) {
        this.followService = followService;
    }

    @GetMapping
    public ResponseEntity<?> list(Authentication auth) {
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "请先登录"));
        }
        return ResponseEntity.ok(followService.list(auth.getName()));
    }

    @PostMapping
    public ResponseEntity<?> add(Authentication auth, @RequestBody Map<String, String> payload) {
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "请先登录"));
        }
        try {
            FollowDTO dto = followService.add(auth.getName(),
                    payload.get("type"), payload.get("targetValue"));
            return ResponseEntity.ok(dto);
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> remove(Authentication auth, @PathVariable Long id) {
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "请先登录"));
        }
        boolean removed = followService.remove(auth.getName(), id);
        return removed ? ResponseEntity.ok(Map.of("success", true))
                : ResponseEntity.notFound().build();
    }

    @PostMapping("/{id}/seen")
    public ResponseEntity<?> markSeen(Authentication auth, @PathVariable Long id) {
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "请先登录"));
        }
        boolean ok = followService.markSeen(auth.getName(), id);
        return ok ? ResponseEntity.ok(Map.of("success", true))
                : ResponseEntity.notFound().build();
    }

    @PostMapping("/seen-all")
    public ResponseEntity<?> markAllSeen(Authentication auth) {
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "请先登录"));
        }
        followService.markAllSeen(auth.getName());
        return ResponseEntity.ok(Map.of("success", true));
    }
}
