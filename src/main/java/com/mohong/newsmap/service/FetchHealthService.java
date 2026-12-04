package com.mohong.newsmap.service;

import com.mohong.newsmap.entity.FetchRound;
import com.mohong.newsmap.repository.FetchRoundRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 采集健康度内存聚合：NewsFetchService 每轮/每源上报，健康面板读取。
 *
 * 内存层只放最近 48 轮（= 24 小时 @30 分钟/轮），供面板实时刷新；
 * 每轮结束同时落库一行（fetch_round 表，保留 14 天），跨重启可查趋势。
 */
@Service
public class FetchHealthService {

    private static final Logger log = LoggerFactory.getLogger(FetchHealthService.class);

    private static final int MAX_ROUNDS = 48;
    private static final DateTimeFormatter TIME_FMT =
            DateTimeFormatter.ofPattern("MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

    /** 单源统计：key 约定「媒体·NPR World」/「国家·USA」/「GDELT」 */
    public static class SourceStat {
        volatile long successCount;
        volatile long failCount;
        volatile long lastSuccessAt;
        volatile long lastFailAt;
        volatile int lastFailStatus;
    }

    /** 单轮采集结果 */
    public record RoundRecord(long startAt, long durationMs,
                              int mediaNew, int gdeltNew, int countryNew, int totalNew,
                              int countryOk, int countryFailed,
                              boolean gdeltBlocked, long gdeltBlockedUntil,
                              boolean proxyCooldown, long proxyCooldownUntil) {}

    private final Map<String, SourceStat> sources = new ConcurrentHashMap<>();
    private final Deque<RoundRecord> rounds = new ArrayDeque<>();
    private volatile long roundStartAt;
    private volatile boolean roundInProgress;

    /** 落库依赖：可选注入（单测无 Spring 上下文时为 null，persist 静默跳过） */
    private FetchRoundRepository roundRepository;
    private TransactionTemplate transactionTemplate;

    @Autowired(required = false)
    void setPersistence(FetchRoundRepository roundRepository, TransactionTemplate transactionTemplate) {
        this.roundRepository = roundRepository;
        this.transactionTemplate = transactionTemplate;
    }

    // ---- 由 NewsFetchService 暴露的熔断状态（快照时读取） ----
    private volatile long gdeltBlockedUntil;
    private volatile long proxyCooldownUntil;
    private volatile int countryOk;
    private volatile int countryFailed;

    /** 采集轮开始（采集线程独占，无需并发防护） */
    public void beginRound() {
        roundStartAt = System.currentTimeMillis();
        roundInProgress = true;
    }

    /** 采集轮结束：汇总本轮并保留（超出上限丢最旧），同时落库一行（重启不清零） */
    public synchronized void endRound(int mediaNew, int gdeltNew, int countryNew) {
        RoundRecord record = new RoundRecord(roundStartAt, System.currentTimeMillis() - roundStartAt,
                mediaNew, gdeltNew, countryNew, mediaNew + gdeltNew + countryNew,
                countryOk, countryFailed,
                System.currentTimeMillis() < gdeltBlockedUntil, gdeltBlockedUntil,
                System.currentTimeMillis() < proxyCooldownUntil, proxyCooldownUntil);
        rounds.addLast(record);
        while (rounds.size() > MAX_ROUNDS) rounds.removeFirst();
        roundInProgress = false;
        persist(record);
    }

    /**
     * 落库单轮 + 顺带清理 14 天前的旧行。
     * 采集健康是运维指标，任何持久化失败都不能影响采集本身——吞掉并告警。
     */
    private void persist(RoundRecord r) {
        if (roundRepository == null) return; // 单测环境无仓库，静默跳过
        try {
            FetchRound row = new FetchRound();
            row.setStartedAt(LocalDateTime.ofInstant(Instant.ofEpochMilli(r.startAt()), ZoneId.systemDefault()));
            row.setDurationMs((int) Math.min(r.durationMs(), Integer.MAX_VALUE));
            row.setMediaNew(r.mediaNew());
            row.setGdeltNew(r.gdeltNew());
            row.setCountryNew(r.countryNew());
            row.setTotalNew(r.totalNew());
            row.setCountryOk(r.countryOk());
            row.setCountryFailed(r.countryFailed());
            row.setGdeltBlocked(r.gdeltBlocked());
            row.setProxyCooldown(r.proxyCooldown());
            roundRepository.save(row);
            // 14 天前的过期行顺手删掉；@Modifying 需要事务，save 自带，delete 需要显式包一层
            transactionTemplate.executeWithoutResult(tx ->
                    roundRepository.deleteByStartedAtBefore(LocalDateTime.now().minusDays(14)));
        } catch (Exception e) {
            log.warn("PRTS HEALTH: 采集轮落库失败（不影响采集）- {}", e.getMessage());
        }
    }

    public void recordSuccess(String sourceKey) {
        SourceStat stat = sources.computeIfAbsent(sourceKey, k -> new SourceStat());
        stat.successCount++;
        stat.lastSuccessAt = System.currentTimeMillis();
    }

    public void recordFailure(String sourceKey, int httpStatus) {
        SourceStat stat = sources.computeIfAbsent(sourceKey, k -> new SourceStat());
        stat.failCount++;
        stat.lastFailAt = System.currentTimeMillis();
        stat.lastFailStatus = httpStatus;
    }

    // ---- NewsFetchService 回写通道状态 ----
    public void reportGdeltBlockedUntil(long until) { this.gdeltBlockedUntil = until; }
    public void reportProxyCooldownUntil(long until) { this.proxyCooldownUntil = until; }
    public void reportCountryRound(int ok, int failed) { this.countryOk = ok; this.countryFailed = failed; }
    public long getGdeltBlockedUntil() { return gdeltBlockedUntil; }
    public long getProxyCooldownUntil() { return proxyCooldownUntil; }

    /** 健康面板快照（只含可序列化结构） */
    public Map<String, Object> snapshot(int llmCallsToday, boolean llmAvailable) {
        return snapshot(llmCallsToday, llmAvailable, null);
    }

    /** 健康面板快照（附带 LLM 状态说明，如「熔断中（剩余 12 分钟）」） */
    public Map<String, Object> snapshot(int llmCallsToday, boolean llmAvailable, String llmNote) {
        Map<String, Object> result = new LinkedHashMap<>();
        long now = System.currentTimeMillis();

        Map<String, Object> status = new LinkedHashMap<>();
        status.put("roundInProgress", roundInProgress);
        status.put("gdeltBlocked", now < gdeltBlockedUntil);
        status.put("gdeltBlockedUntil", gdeltBlockedUntil > 0 ? TIME_FMT.format(Instant.ofEpochMilli(gdeltBlockedUntil)) : null);
        status.put("proxyCooldown", now < proxyCooldownUntil);
        status.put("proxyCooldownUntil", proxyCooldownUntil > 0 ? TIME_FMT.format(Instant.ofEpochMilli(proxyCooldownUntil)) : null);
        status.put("llmAvailable", llmAvailable);
        status.put("llmCallsToday", llmCallsToday);
        status.put("llmNote", llmNote);
        result.put("status", status);

        result.put("rounds", rounds.stream().toList()); // 旧→新，前端自行取尾部

        Map<String, Object> src = new LinkedHashMap<>();
        sources.forEach((k, v) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("successCount", v.successCount);
            m.put("failCount", v.failCount);
            m.put("lastSuccessAt", v.lastSuccessAt > 0 ? TIME_FMT.format(Instant.ofEpochMilli(v.lastSuccessAt)) : null);
            m.put("lastFailAt", v.lastFailAt > 0 ? TIME_FMT.format(Instant.ofEpochMilli(v.lastFailAt)) : null);
            m.put("lastFailStatus", v.lastFailStatus > 0 ? v.lastFailStatus : null);
            src.put(k, m);
        });
        result.put("sources", src);
        return result;
    }
}
