package com.mohong.newsmap.service;

import com.mohong.newsmap.config.SseBroadcaster;
import com.mohong.newsmap.dto.CreateNewsRequest;
import com.mohong.newsmap.dto.NewsItemDTO;
import com.mohong.newsmap.dto.UpdateNewsRequest;
import com.mohong.newsmap.entity.Country;
import com.mohong.newsmap.entity.NewsItem;
import com.mohong.newsmap.repository.CountryRepository;
import com.mohong.newsmap.repository.NewsItemRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * 新闻写路径：创建（向量化/语义分类 → 事务内落库 → 提交后聚类挂载与 SSE 广播）、更新、软删。
 *
 * 关键约束（拆分时原样保留）：
 * 1) 国家查询、ONNX 向量化、语义分类都在事务外执行；{@link TransactionTemplate} 只包实体装配与 save，
 *    否则采集一轮几十条会各占几十秒连接池；
 * 2) 聚类与广播注册在 afterCommit，异常只记日志，绝不把入库事务标记 rollback-only；
 * 3) createNews 的 notify 语义：采集通道传 false（轮末汇总广播），管理端传 true（单条即时可见）。
 */
public class NewsWriteService {

    private static final Logger log = LoggerFactory.getLogger(NewsWriteService.class);

    private final NewsItemRepository newsItemRepository;
    private final CountryRepository countryRepository;
    private final SseBroadcaster sseBroadcaster;
    private final EventClusterService eventClusterService;
    private final EmbeddingService embeddingService;
    private final EmbeddingKnnClassifier embeddingKnnClassifier;
    private final LLMService llmService;
    private final NewsDtoMapper mapper;
    /** 手工事务模板：入库事务只包实体装配与 save，LLM 分类等在事务外完成 */
    private final TransactionTemplate txTemplate;

    public NewsWriteService(NewsItemRepository newsItemRepository,
                            CountryRepository countryRepository,
                            SseBroadcaster sseBroadcaster,
                            EventClusterService eventClusterService,
                            EmbeddingService embeddingService,
                            EmbeddingKnnClassifier embeddingKnnClassifier,
                            LLMService llmService,
                            PlatformTransactionManager txManager,
                            NewsDtoMapper mapper) {
        this.newsItemRepository = newsItemRepository;
        this.countryRepository = countryRepository;
        this.sseBroadcaster = sseBroadcaster;
        this.eventClusterService = eventClusterService;
        this.embeddingService = embeddingService;
        this.embeddingKnnClassifier = embeddingKnnClassifier;
        this.llmService = llmService;
        this.mapper = mapper;
        this.txTemplate = new TransactionTemplate(txManager);
    }

    public NewsItemDTO createNews(CreateNewsRequest request) {
        return createNews(request, true);
    }

    /**
     * @param notify 是否在提交后逐条广播 created:id。
     *               采集通道传 false：一轮几十条会触发几十次推送，改为由
     *               {@code NewsItemProcessor} 在轮末汇总广播一次 batch。
     *               管理端手工创建仍传 true，单条即时可见。
     */
    public NewsItemDTO createNews(CreateNewsRequest request, boolean notify) {
        // 下面三段都在事务外执行：国家查询、ONNX 向量化、语义分类（可能调 LLM，单次 4~20 秒）。
        // 若放进事务，每条入库都会占着数据库连接几十秒，采集一轮几十条就能把连接池拖住。
        Country country = countryRepository.findByCode(request.getCountryCode().toUpperCase())
                .orElseThrow(() -> new IllegalArgumentException("国家不存在: " + request.getCountryCode()));

        // 语义向量：标题+摘要编码（模型停用时为 null，所有下游环节容忍空值）。
        // 在写实体前算好——kNN 兜底与聚类向量通道共用这一份。
        String embedText = request.getTitle()
                + (request.getSummary() != null ? " " + request.getSummary() : "");
        float[] vec = embeddingService.embed(embedText);

        String tag = request.getTag() != null ? request.getTag().toUpperCase() : "GENERAL";
        if ("GENERAL".equals(tag)) {
            // 两道语义兜底：先 kNN（存量样本近邻投票，毫秒级），未命中再 LLM（真正读懂内容，秒级+有日配额）。
            // 两道都放弃才保持 GENERAL，宁缺毋滥。
            Optional<String> inferred = embeddingKnnClassifier.classify(embedText, vec);
            if (inferred.isPresent()) {
                tag = inferred.get();
                log.info("PRTS TAG: kNN 兜底分类 {} - {}", tag, request.getTitle());
            } else {
                Optional<String> llmTag = llmService.classifyTag(request.getTitle(), request.getSummary());
                if (llmTag.isPresent()) {
                    tag = llmTag.get();
                    log.info("PRTS TAG: LLM 语义分类 {} - {}", tag, request.getTitle());
                }
            }
        }

        final String resolvedTag = tag;
        return txTemplate.execute(status -> persistNews(request, country, vec, resolvedTag, notify));
    }

    /** 事务内部分：仅实体装配与落库（毫秒级），分类与向量已在外层算好 */
    private NewsItemDTO persistNews(CreateNewsRequest request, Country country, float[] vec,
                                    String tag, boolean notify) {
        NewsItem item = new NewsItem();
        item.setCountry(country);
        item.setTitle(request.getTitle());
        item.setSummary(normalizeSummary(request.getSummary()));
        item.setTimeDesc(request.getTimeDesc() != null ? request.getTimeDesc() : "刚刚");
        item.setTag(tag);
        item.setSeverity(request.getSeverity() != null ? request.getSeverity().toUpperCase() : "STBL");
        item.setSourceUrl(request.getSourceUrl());
        item.setEmbedding(EmbeddingService.toBytes(vec));
        item.setIsActive(true);
        // 优先使用 RSS 解析出的真实发布时间；后台手工创建时才落到当前时间
        item.setPublishedAt(request.getPublishedAt() != null
                ? request.getPublishedAt()
                : LocalDateTime.now());

        NewsItem saved = newsItemRepository.save(item);

        // 非 GENERAL 的已分类新闻注册为 kNN 种子，分类器随数据生长
        embeddingKnnClassifier.addSample(tag, vec);

        // 事件聚类与 SSE 广播放到事务提交之后执行：
        // 1) 聚类内部的仓库异常不会把本事务标记 rollback-only，"聚类失败不阻断入库"才真正成立；
        // 2) 广播时数据必然已提交可见，客户端刷新不会查空。
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    attachAndBroadcast(saved, notify);
                }
            });
        } else {
            attachAndBroadcast(saved, notify);
        }
        return mapper.toAdminDTO(saved);
    }

    /**
     * 事务提交后挂接事件并广播；失败只记日志。
     *
     * @param notify 采集通道传 false：一轮几十条逐条推送没有意义，改由轮末汇总成一条 batch；
     *               管理端手工创建传 true，单条即时可见。
     */
    private void attachAndBroadcast(NewsItem saved, boolean notify) {
        try {
            eventClusterService.attachToEvent(saved);
        } catch (Exception e) {
            log.warn("EVENT: 聚类失败（新闻已入库）id={} - {}", saved.getId(), e.getMessage());
        }
        if (notify) {
            sseBroadcaster.broadcastNewsUpdate("created:" + saved.getId());
        }
    }

    public NewsItemDTO updateNews(Long id, UpdateNewsRequest request) {
        NewsItem item = newsItemRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("新闻不存在: " + id));

        if (request.getCountryCode() != null) {
            Country country = countryRepository.findByCode(request.getCountryCode().toUpperCase())
                    .orElseThrow(() -> new IllegalArgumentException("国家不存在: " + request.getCountryCode()));
            item.setCountry(country);
        }
        if (request.getTitle() != null) item.setTitle(request.getTitle());
        if (request.getTimeDesc() != null) item.setTimeDesc(request.getTimeDesc());
        if (request.getTag() != null) item.setTag(request.getTag().toUpperCase());
        if (request.getSeverity() != null) item.setSeverity(request.getSeverity().toUpperCase());
        if (request.getSourceUrl() != null) item.setSourceUrl(request.getSourceUrl());

        NewsItem saved = newsItemRepository.save(item);
        sseBroadcaster.broadcastNewsUpdate("updated:" + saved.getId());
        return mapper.toAdminDTO(saved);
    }

    public void deleteNews(Long id) {
        NewsItem item = newsItemRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("新闻不存在: " + id));
        item.setIsActive(false);
        newsItemRepository.save(item);
        sseBroadcaster.broadcastNewsUpdate("deleted:" + id);
    }

    /**
     * 摘要归一：压制换行与连续空白、去掉首尾空白、超长截断。
     * RSS 摘要常带 <p> 剥除后留下的多个空格，直接入库会让卡片里出现大片空白。
     */
    private static String normalizeSummary(String summary) {
        if (summary == null) return null;
        String cleaned = summary.replaceAll("\\s+", " ").trim();
        if (cleaned.isEmpty()) return null;
        return cleaned.length() > 1000 ? cleaned.substring(0, 997) + "..." : cleaned;
    }
}
