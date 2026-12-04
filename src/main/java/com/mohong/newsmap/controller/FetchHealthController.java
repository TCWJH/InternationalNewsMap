package com.mohong.newsmap.controller;

import com.mohong.newsmap.repository.FetchRoundRepository;
import com.mohong.newsmap.service.FetchHealthService;
import com.mohong.newsmap.service.LLMService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 采集健康度接口（仅管理员）：最近 48 轮采集明细、各源成功/失败统计、
 * 熔断状态与 LLM 调用计数。路径在 /api/admin/** 下，由 SecurityConfig 统一要求 ADMIN 角色。
 */
@RestController
@RequestMapping("/api/admin/health")
public class FetchHealthController {

    private final FetchHealthService healthService;
    private final LLMService llmService;
    private final FetchRoundRepository roundRepository;

    public FetchHealthController(FetchHealthService healthService, LLMService llmService,
                                 FetchRoundRepository roundRepository) {
        this.healthService = healthService;
        this.llmService = llmService;
        this.roundRepository = roundRepository;
    }

    @GetMapping("/fetch")
    public ResponseEntity<Map<String, Object>> fetchHealth() {
        return ResponseEntity.ok(healthService.snapshot(llmService.callsToday(), llmService.available(), llmService.statusNote()));
    }

    /**
     * 采集趋势（按天聚合，跨重启）：回答「采集量从哪天开始掉的、掉在哪个通道」。
     * days 上限 14（落库保留窗口）。返回 [{date, total, media, gdelt, country, countryOk, countryFailed}]。
     */
    @GetMapping("/history")
    public ResponseEntity<List<Map<String, Object>>> history(@RequestParam(defaultValue = "7") int days) {
        int window = Math.max(1, Math.min(days, 14));
        LocalDate since = LocalDate.now().minusDays(window - 1);
        // 按天内存聚合：行量（48/天）小到不值得冒 JPQL 方言函数的风险
        Map<LocalDate, long[]> byDay = new LinkedHashMap<>();
        for (Object[] row : roundRepository.findRoundsSince(since.atStartOfDay())) {
            LocalDate day = ((LocalDateTime) row[0]).toLocalDate();
            long[] agg = byDay.computeIfAbsent(day, k -> new long[6]);
            agg[0] += ((Number) row[1]).longValue();
            agg[1] += ((Number) row[2]).longValue();
            agg[2] += ((Number) row[3]).longValue();
            agg[3] += ((Number) row[4]).longValue();
            agg[4] += ((Number) row[5]).longValue();
            agg[5] += ((Number) row[6]).longValue();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        byDay.entrySet().stream()
                .sorted(Map.Entry.<LocalDate, long[]>comparingByKey().reversed())
                .forEach(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("date", e.getKey().toString());
                    m.put("total", e.getValue()[0]);
                    m.put("media", e.getValue()[1]);
                    m.put("gdelt", e.getValue()[2]);
                    m.put("country", e.getValue()[3]);
                    m.put("countryOk", e.getValue()[4]);
                    m.put("countryFailed", e.getValue()[5]);
                    result.add(m);
                });
        return ResponseEntity.ok(result);
    }
}
