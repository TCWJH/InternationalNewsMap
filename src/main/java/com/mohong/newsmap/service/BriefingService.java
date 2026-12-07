package com.mohong.newsmap.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mohong.newsmap.dto.BriefingDTO;
import com.mohong.newsmap.dto.BriefingHighlightDTO;
import com.mohong.newsmap.dto.BriefingSectionDTO;
import com.mohong.newsmap.entity.DailyBriefing;
import com.mohong.newsmap.repository.DailyBriefingRepository;
import com.mohong.newsmap.repository.NewsEventRepository;
import com.mohong.newsmap.repository.NewsItemRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 每日简报（核心目标：方便每天了解世界发生了什么）。
 *
 * 数据来源：已有的事件聚类结果。一天之内「有报道推进」的事件，就是这一天世界的动向。
 * 排序公式（见 {@link BriefingSelector#score}）：
 *   严重度权重 × 当日报道数加成 × 事件链长度加成 × 新事件加成
 * 再加一层多样性约束：同一主题最多占 2 个位置，避免头条被同一话题刷屏。
 *
 * 职责划分（同包协作类）：
 *  - {@link BriefingSelector}：事件聚合、打分排序、头条挑选与主题分组；
 *  - {@link BriefingComposer}：一句话摘要（TextRank）与头条 DTO 装配；
 *  - {@link BriefingSnapshotStore}：快照读写、冻结与 15 分钟刷新判定。
 *
 * 快照语义：历史日期生成一次即冻结；当天允许每 15 分钟刷新一次（页面标注「数据截至」），
 * 否则一天里随着采集不断变化，用户会觉得「昨天看的内容和今天不一样」。
 */
@Service
public class BriefingService {

    private static final Logger log = LoggerFactory.getLogger(BriefingService.class);

    /** 包内共享的时区/日期格式：选取、合成、快照三处保持一致 */
    static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final NewsItemRepository newsItemRepository;
    private final LLMService llmService;
    private final TransactionTemplate txTemplate;
    private final BriefingSelector selector;
    private final BriefingSnapshotStore snapshots;
    /** 头条摘要升级专用单线程池：LLM 慢（每条约 10s），不能挡住简报接口的首屏响应 */
    private final ExecutorService llmUpgradePool = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "briefing-llm-upgrade");
        t.setDaemon(true);
        return t;
    });
    /** 同一时刻只允许一个升级任务，避免并发请求重复烧配额 */
    private final AtomicBoolean upgradeRunning = new AtomicBoolean(false);
    /**
     * 事件摘要缓存：key=eventId，value=[报道数签名, LLM 摘要]。
     * 简报每 15 分钟刷新一次，若不复用，同一批头条一天会被反复重写 90 多次、烧穿日配额；
     * 报道数变化（说明有新增报道）时才重新生成。
     */
    private final Map<Long, String[]> summaryCache = new ConcurrentHashMap<>();
    private static final int SUMMARY_CACHE_LIMIT = 800;

    /** 单次简报生成的 LLM 摘要预算：只升级头条，避免预算消耗在低分事件上 */
    private static final int LLM_SUMMARY_BUDGET = 10;

    public BriefingService(NewsItemRepository newsItemRepository,
                           NewsEventRepository eventRepository,
                           DailyBriefingRepository briefingRepository,
                           ObjectMapper objectMapper,
                           TextRankService textRankService,
                           LLMService llmService,
                           PlatformTransactionManager txManager) {
        this.newsItemRepository = newsItemRepository;
        this.llmService = llmService;
        this.txTemplate = new TransactionTemplate(txManager);
        BriefingComposer composer = new BriefingComposer(textRankService);
        this.selector = new BriefingSelector(newsItemRepository, eventRepository, composer);
        this.snapshots = new BriefingSnapshotStore(briefingRepository, objectMapper);
    }

    /**
     * 取指定日期的简报；date 为空时取「最近有数据的一天」。
     * 命中未过期的快照直接返回，否则重算并落库。
     */
    public BriefingDTO get(String dateParam) {
        LocalDate date = resolveDate(dateParam);
        // 事务内只做查询/组装/落库（毫秒级）；LLM 摘要升级放到事务外，
        // 否则 10 条头条 × 最长 60s 会让一个事务占着数据库连接好几分钟。
        BriefingSelector.BuildResult built = txTemplate.execute(status -> loadOrBuild(date));
        return applyLlmSummaries(built);
    }

    /** 事务内部分：命中快照直接返回，否则重算并落库 */
    private BriefingSelector.BuildResult loadOrBuild(LocalDate date) {
        Optional<DailyBriefing> snapshot = snapshots.find(date);
        BriefingDTO previous = null;
        if (snapshot.isPresent()) {
            DailyBriefing saved = snapshot.get();
            // 刷新基准是「最新数据日」而不是日历日：凌晨 0 点后数据往往还停在昨天，
            // 若按日历日判断，最新简报会永远走冻结快照；而新一天的数据一旦落库，
            // 旧日期自然变成历史快照，无需再特判。
            LocalDate latestDataDate = toLocalDate(newsItemRepository.findLatestPublishedDate());
            previous = snapshots.deserialize(saved);
            if (!snapshots.refreshDue(saved, date, latestDataDate) && previous != null) {
                return BriefingSelector.BuildResult.cached(previous, date);
            }
        }

        BriefingSelector.BuildResult built = selector.build(date, LocalDate.now(ZONE));
        // 同一事件沿用上一版 LLM 摘要，避免刷新窗口期（后台升级完成前）摘要退回原文
        BriefingSnapshotStore.inheritHighlightSummaries(previous, built.dto());
        snapshots.persist(date, built.dto());
        return built;
    }

    /**
     * 事务外：头条摘要升级改为后台单线程异步执行。
     * 本次请求立即返回（摘要为 TextRank/标题拼接的原值），升级完成后回写快照，
     * 后续请求即可拿到 LLM 版本——避免每 15 分钟刷新时把接口阻塞一分多钟。
     */
    private BriefingDTO applyLlmSummaries(BriefingSelector.BuildResult built) {
        if (built == null) return null;
        if (!built.upgradePending() || !llmService.available()) return built.dto();
        if (!upgradeRunning.compareAndSet(false, true)) return built.dto();
        llmUpgradePool.submit(() -> {
            try {
                upgradeHighlightSummaries(built.dto().getHighlights(), built.titleById(), built.summaryById());
                txTemplate.executeWithoutResult(status -> snapshots.persist(built.date(), built.dto()));
                log.info("BRIEFING: 头条摘要 LLM 升级完成 {}（后台任务）", built.date());
            } catch (Exception e) {
                log.warn("BRIEFING: 头条摘要 LLM 升级失败 {} - {}", built.date(), e.getMessage());
            } finally {
                upgradeRunning.set(false);
            }
        });
        return built.dto();
    }

    /** 有数据的最近若干天，供前端日期切换 */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> recentDates(int limit) {
        int max = Math.max(1, Math.min(limit, 60));
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object[] row : newsItemRepository.findRecentPublishedDates(max)) {
            LocalDate d = toLocalDate(row[0]);
            if (d == null) continue;
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", d.format(DATE_FMT));
            item.put("count", ((Number) row[1]).intValue());
            result.add(item);
        }
        return result;
    }

    /** 强制重算（管理员用）：删掉旧快照后重建并落库（与 WeeklyService.regenerate 行为一致） */
    public BriefingDTO regenerate(String dateParam) {
        LocalDate date = resolveDate(dateParam);
        BriefingSelector.BuildResult built = txTemplate.execute(status -> {
            snapshots.delete(date);
            BriefingSelector.BuildResult b = selector.build(date, LocalDate.now(ZONE));
            snapshots.persist(date, b.dto());
            return b;
        });
        return applyLlmSummaries(built);
    }

    /**
     * 每天 07:00 预生成当天简报，用户早上打开即可秒开。
     * 生成失败不影响其它任务。
     */
    @Scheduled(cron = "0 0 7 * * *")
    public void warmUpToday() {
        try {
            get(LocalDate.now(ZONE).format(DATE_FMT));
            log.info("每日简报预生成完成：{}", LocalDate.now(ZONE));
        } catch (Exception e) {
            log.warn("每日简报预生成失败：{}", e.getMessage());
        }
    }

    // ==================== 构建入口 ====================

    /** 构建简报内容（兼容入口；LLM 升级由调用方在事务外单独触发） */
    protected BriefingDTO build(LocalDate date, LocalDate today) {
        return selector.build(date, today).dto();
    }

    /**
     * 头条摘要 LLM 升级：对选中的头条（按分数顺序，预算内）用 LLM 把多条报道
     * 提炼成 2 句事件级摘要；LLM 不可用/失败时保留原摘要（TextRank/标题拼接），零降级风险。
     */
    private void upgradeHighlightSummaries(List<BriefingHighlightDTO> highlights,
                                           Map<Long, String> titleById, Map<Long, String> summaryById) {
        if (highlights == null || highlights.isEmpty() || !llmService.available()) return;
        int budget = LLM_SUMMARY_BUDGET;
        for (BriefingHighlightDTO dto : highlights) {
            List<Long> newsIds = dto.getNewsIds();
            if (newsIds == null || newsIds.size() < 2) continue;

            // 报道数没变就复用上次结果，不重复调用 LLM
            String signature = String.valueOf(newsIds.size());
            String[] cached = summaryCache.get(dto.getEventId());
            if (cached != null && signature.equals(cached[0])) {
                dto.setSummary(cached[1]);
                continue;
            }
            if (budget <= 0) break;

            List<String> titles = new ArrayList<>();
            List<String> summaries = new ArrayList<>();
            for (Long id : newsIds) {
                titles.add(titleById.getOrDefault(id, ""));
                summaries.add(summaryById.get(id));
            }
            String llmSummary = llmService.eventSummary(dto.getTitle(), titles, summaries);
            if (llmSummary != null && !llmSummary.isBlank()) {
                dto.setSummary(llmSummary);
                budget--;
                if (summaryCache.size() > SUMMARY_CACHE_LIMIT) summaryCache.clear();
                summaryCache.put(dto.getEventId(), new String[]{signature, llmSummary});
                log.debug("BRIEFING: 头条摘要 LLM 升级 eventId={} - {}", dto.getEventId(),
                        llmSummary.substring(0, Math.min(40, llmSummary.length())));
            }
        }
    }

    // ==================== 纯函数入口（保持既有调用方/测试可见性） ====================

    /** 排序分：见 {@link BriefingSelector#score} */
    static double score(BriefingHighlightDTO item, boolean isNew) {
        return BriefingSelector.score(item, isNew);
    }

    /** 排序理由：见 {@link BriefingSelector#explain} */
    static List<String> explain(BriefingHighlightDTO item, boolean isNew) {
        return BriefingSelector.explain(item, isNew);
    }

    /** 头条挑选：见 {@link BriefingSelector#pickHighlights} */
    static List<BriefingHighlightDTO> pickHighlights(List<BriefingHighlightDTO> sorted) {
        return BriefingSelector.pickHighlights(sorted);
    }

    /** 主题分组：见 {@link BriefingSelector#buildSections} */
    static List<BriefingSectionDTO> buildSections(List<BriefingHighlightDTO> sorted,
                                                  List<BriefingHighlightDTO> highlights) {
        return BriefingSelector.buildSections(sorted, highlights);
    }

    /** 一句话摘要：见 {@link BriefingComposer#buildSummary} */
    static String buildSummary(List<Long> newsIds, Map<Long, String> titleById, Map<Long, String> summaryById) {
        return BriefingComposer.buildSummary(newsIds, titleById, summaryById);
    }

    // ==================== 工具 ====================

    private LocalDate resolveDate(String dateParam) {
        if (dateParam != null && !dateParam.isBlank()) {
            try {
                return LocalDate.parse(dateParam.trim(), DATE_FMT);
            } catch (Exception e) {
                log.debug("非法日期参数 {}，回退到最新日期", dateParam);
            }
        }
        LocalDate latest = toLocalDate(newsItemRepository.findLatestPublishedDate());
        return latest != null ? latest : LocalDate.now(ZONE);
    }

    private LocalDate toLocalDate(Object value) {
        if (value == null) return null;
        if (value instanceof LocalDate ld) return ld;
        if (value instanceof java.sql.Date sd) return sd.toLocalDate();
        if (value instanceof java.util.Date d) return d.toInstant().atZone(ZONE).toLocalDate();
        try {
            return LocalDate.parse(value.toString().substring(0, 10));
        } catch (Exception e) {
            return null;
        }
    }
}
