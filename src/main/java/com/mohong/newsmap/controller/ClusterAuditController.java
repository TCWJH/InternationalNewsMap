package com.mohong.newsmap.controller;

import com.mohong.newsmap.service.EventClusterService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 聚类质检接口（仅管理员）：随机抽活跃事件，展示成员标题与归并得分，
 * 供人工评估相似度阈值的合理性。路径在 /api/admin/** 下，由 SecurityConfig 统一要求 ADMIN 角色。
 */
@RestController
@RequestMapping("/api/admin/cluster")
public class ClusterAuditController {

    private final EventClusterService clusterService;

    public ClusterAuditController(EventClusterService clusterService) {
        this.clusterService = clusterService;
    }

    /** 随机抽 limit 个活跃事件（默认 8，最大 20），含成员标题与得分 */
    @GetMapping("/audit")
    public ResponseEntity<List<Map<String, Object>>> audit(@RequestParam(defaultValue = "8") int limit) {
        return ResponseEntity.ok(clusterService.auditSample(limit));
    }
}
