package com.mohong.newsmap.controller;

import com.mohong.newsmap.service.EventClusterService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 事件聚类维护接口（仅管理员）：调整阈值或数据异常时全量重算。
 * 路径在 /api/admin/** 下，由 SecurityConfig 统一要求 ADMIN 角色。
 */
@RestController
@RequestMapping("/api/admin/events")
public class EventAdminController {

    private final EventClusterService eventClusterService;

    public EventAdminController(EventClusterService eventClusterService) {
        this.eventClusterService = eventClusterService;
    }

    @PostMapping("/rebuild")
    public ResponseEntity<Map<String, Object>> rebuild() {
        return ResponseEntity.ok(eventClusterService.rebuildAll());
    }
}
