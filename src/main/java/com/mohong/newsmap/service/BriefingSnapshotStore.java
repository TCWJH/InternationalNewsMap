package com.mohong.newsmap.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mohong.newsmap.dto.BriefingDTO;
import com.mohong.newsmap.dto.BriefingHighlightDTO;
import com.mohong.newsmap.entity.DailyBriefing;
import com.mohong.newsmap.repository.DailyBriefingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * 快照读写与刷新判定。
 *
 * 快照语义：历史日期生成一次即冻结；当天允许每 15 分钟刷新一次（页面标注「数据截至」），
 * 否则一天里随着采集不断变化，用户会觉得「昨天看的内容和今天不一样」。
 * 刷新基准是「最新数据日」而不是日历日：凌晨 0 点后数据往往还停在昨天，
 * 若按日历日判断，最新简报会永远走冻结快照；而新一天的数据一旦落库，
 * 旧日期自然变成历史快照，无需再特判。
 */
class BriefingSnapshotStore {

    private static final Logger log = LoggerFactory.getLogger(BriefingSnapshotStore.class);

    /** 当天快照的刷新间隔（分钟） */
    private static final long TODAY_REFRESH_MINUTES = 15;

    private final DailyBriefingRepository briefingRepository;
    private final ObjectMapper objectMapper;

    BriefingSnapshotStore(DailyBriefingRepository briefingRepository, ObjectMapper objectMapper) {
        this.briefingRepository = briefingRepository;
        this.objectMapper = objectMapper;
    }

    /** 读取指定日期的快照 */
    Optional<DailyBriefing> find(LocalDate date) {
        return briefingRepository.findByBriefDate(date);
    }

    /** 删除指定日期的快照（强制重算用） */
    void delete(LocalDate date) {
        briefingRepository.findByBriefDate(date).ifPresent(briefingRepository::delete);
    }

    /** 当天快照是否已过刷新窗口；历史日期永远冻结 */
    boolean refreshDue(DailyBriefing saved, LocalDate date, LocalDate latestDataDate) {
        // generatedAt 理论上非空，但历史数据可能为 null（null 视为需要刷新）
        return date.equals(latestDataDate)
                && Optional.ofNullable(saved.getGeneratedAt())
                        .orElse(LocalDateTime.MIN)
                        .isBefore(LocalDateTime.now(BriefingService.ZONE).minusMinutes(TODAY_REFRESH_MINUTES));
    }

    /** 落库快照；写失败只记日志，不影响本次返回（快照只是加速与冻结手段） */
    void persist(LocalDate date, BriefingDTO dto) {
        try {
            DailyBriefing entity = briefingRepository.findByBriefDate(date).orElseGet(DailyBriefing::new);
            entity.setBriefDate(date);
            entity.setPayload(objectMapper.writeValueAsString(dto));
            entity.setGeneratedAt(LocalDateTime.now(BriefingService.ZONE));
            entity.setNewsCount(dto.getStats() != null ? dto.getStats().getNewsCount() : 0);
            entity.setEventCount(dto.getStats() != null ? dto.getStats().getEventCount() : 0);
            briefingRepository.save(entity);
        } catch (Exception e) {
            log.warn("保存每日简报快照失败 {}：{}", date, e.getMessage());
        }
    }

    BriefingDTO deserialize(DailyBriefing saved) {
        try {
            return objectMapper.readValue(saved.getPayload(), BriefingDTO.class);
        } catch (Exception e) {
            log.warn("简报快照反序列化失败，将重算 {}：{}", saved.getBriefDate(), e.getMessage());
            return null;
        }
    }

    /**
     * 事件未变时沿用上一版 LLM 摘要，避免刷新窗口期摘要退回原文。
     * 刷新时先落库的 dto 用的是原始摘要，若直接覆盖快照，
     * 后台升级完成前（约 10 秒/条）所有请求都会退回原始摘要。
     */
    static void inheritHighlightSummaries(BriefingDTO previous, BriefingDTO current) {
        if (previous == null || previous.getHighlights() == null || current.getHighlights() == null) return;
        Map<Long, String> prev = new HashMap<>();
        for (BriefingHighlightDTO h : previous.getHighlights()) {
            if (h.getEventId() != null && h.getSummary() != null && !h.getSummary().isBlank()) {
                prev.put(h.getEventId(), h.getSummary());
            }
        }
        if (prev.isEmpty()) return;
        for (BriefingHighlightDTO h : current.getHighlights()) {
            String kept = prev.get(h.getEventId());
            if (kept != null) h.setSummary(kept);
        }
    }
}
