package com.mohong.newsmap.controller;

import com.mohong.newsmap.dto.BriefingDTO;
import com.mohong.newsmap.service.BriefingService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 每日简报查询（公开只读）。
 *
 * GET /api/briefing            → 最新有数据的一天
 * GET /api/briefing?date=...   → 指定日期（历史日期为冻结快照）
 * GET /api/briefing/dates      → 最近有数据的日期列表（前端切换用）
 */
@RestController
@RequestMapping("/api/briefing")
public class BriefingController {

    private final BriefingService briefingService;

    public BriefingController(BriefingService briefingService) {
        this.briefingService = briefingService;
    }

    @GetMapping
    public ResponseEntity<BriefingDTO> get(@RequestParam(required = false) String date) {
        return ResponseEntity.ok(briefingService.get(date));
    }

    @GetMapping("/dates")
    public ResponseEntity<List<Map<String, Object>>> dates(
            @RequestParam(defaultValue = "14") int limit) {
        return ResponseEntity.ok(briefingService.recentDates(limit));
    }
}
