package com.mohong.newsmap.controller;

import com.mohong.newsmap.dto.BriefingDTO;
import com.mohong.newsmap.service.BriefingService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * 简报维护接口（仅管理员）：排序规则或数据修正后强制重算当天快照。
 * 路径在 /api/admin/** 下，由 SecurityConfig 统一要求 ADMIN 角色。
 */
@RestController
@RequestMapping("/api/admin/briefing")
public class BriefingAdminController {

    private final BriefingService briefingService;

    public BriefingAdminController(BriefingService briefingService) {
        this.briefingService = briefingService;
    }

    @PostMapping("/regenerate")
    public ResponseEntity<BriefingDTO> regenerate(@RequestParam(required = false) String date) {
        return ResponseEntity.ok(briefingService.regenerate(date));
    }
}
