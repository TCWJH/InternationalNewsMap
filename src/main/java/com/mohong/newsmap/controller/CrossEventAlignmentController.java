package com.mohong.newsmap.controller;

import com.mohong.newsmap.service.CrossEventAlignmentService;
import com.mohong.newsmap.service.CrossEventAlignmentService.Report;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 跨事件对齐审查（P1 只读）。
 *
 * <p>只暴露 GET：这一阶段不写库、不触发合并，扫描结果仅用于人工评估精度。
 * 鉴权由 SecurityConfig 的 {@code /api/admin/**} → ROLE_ADMIN 统一兜住。
 */
@RestController
@RequestMapping("/api/admin/alignment")
public class CrossEventAlignmentController {

    private final CrossEventAlignmentService alignmentService;

    public CrossEventAlignmentController(CrossEventAlignmentService alignmentService) {
        this.alignmentService = alignmentService;
    }

    /**
     * @param days      回看天数（默认 14，与事件聚类窗口一致）
     * @param threshold 向量余弦下界（默认 0.75，模糊带起点）
     * @param refresh   强制重算（默认走 10 分钟缓存）
     */
    @GetMapping("/suggestions")
    public Report suggestions(@RequestParam(defaultValue = "14") int days,
                              @RequestParam(defaultValue = "0.75") double threshold,
                              @RequestParam(defaultValue = "false") boolean refresh) {
        return alignmentService.scan(days, threshold, refresh);
    }
}
