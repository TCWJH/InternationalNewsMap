package com.mohong.newsmap.controller;

import com.mohong.newsmap.dto.WeeklyDTO;
import com.mohong.newsmap.service.WeeklyService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 周报 API（公开读取，与每日简报一致）：
 * GET /api/weekly          最新数据所在周的周报（?weekStart=yyyy-MM-dd 指定周期）
 * GET /api/weekly/weeks    可选周期列表
 */
@RestController
@RequestMapping("/api/weekly")
public class WeeklyController {

    private final WeeklyService weeklyService;

    public WeeklyController(WeeklyService weeklyService) {
        this.weeklyService = weeklyService;
    }

    @GetMapping
    public WeeklyDTO get(@RequestParam(required = false) String weekStart) {
        return weeklyService.get(weekStart);
    }

    @GetMapping("/weeks")
    public List<Map<String, Object>> weeks() {
        return weeklyService.availableWeeks();
    }
}
