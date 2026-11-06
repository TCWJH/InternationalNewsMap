package com.mohong.newsmap.controller;

import com.mohong.newsmap.dto.WeeklyDTO;
import com.mohong.newsmap.service.WeeklyService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 周报维护 API（需管理员）：POST /api/admin/weekly/regenerate?weekStart=yyyy-MM-dd */
@RestController
@RequestMapping("/api/admin/weekly")
public class WeeklyAdminController {

    private final WeeklyService weeklyService;

    public WeeklyAdminController(WeeklyService weeklyService) {
        this.weeklyService = weeklyService;
    }

    @PostMapping("/regenerate")
    public Map<String, Object> regenerate(@RequestParam(required = false) String weekStart) {
        WeeklyDTO dto = weeklyService.regenerate(weekStart);
        return Map.of("success", true, "weekStart", String.valueOf(dto.getWeekStart()));
    }
}
