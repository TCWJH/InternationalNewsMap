package com.mohong.newsmap.service;

import com.mohong.newsmap.entity.NewsItem;
import com.mohong.newsmap.repository.NewsItemRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * 重建前的向量回填：缺失向量的新闻分批编码并落库。
 *
 * 编码在批内进行（embedBatch 才有吞吐），落库走 @Modifying 更新；
 * 模型停用时返回 0，重建退回纯词面。每批一个短事务，避免长事务持有行锁。
 */
final class EventEmbeddingBackfill {

    private static final Logger log = LoggerFactory.getLogger(EventEmbeddingBackfill.class);

    /** 向量回填批大小 */
    private static final int EMBED_BATCH = 64;

    private final EmbeddingService embeddingService;
    private final NewsItemRepository newsItemRepository;
    /** 分阶段短事务执行器（由 EventClusterService 注入，见 rebuildAll 注释） */
    private final TransactionTemplate txTemplate;

    EventEmbeddingBackfill(EmbeddingService embeddingService,
                           NewsItemRepository newsItemRepository,
                           TransactionTemplate txTemplate) {
        this.embeddingService = embeddingService;
        this.newsItemRepository = newsItemRepository;
        this.txTemplate = txTemplate;
    }

    /** @return 实际回填条数；模型停用或无缺失时返回 0 */
    int backfill(List<NewsItem> items) {
        if (!embeddingService.isAvailable()) return 0;
        List<NewsItem> missing = new ArrayList<>();
        for (NewsItem item : items) {
            if (item.getEmbedding() == null) missing.add(item);
        }
        if (missing.isEmpty()) return 0;

        long start = System.currentTimeMillis();
        int done = 0;
        for (int from = 0; from < missing.size(); from += EMBED_BATCH) {
            List<NewsItem> batch = missing.subList(from, Math.min(from + EMBED_BATCH, missing.size()));
            List<String> texts = new ArrayList<>(batch.size());
            for (NewsItem item : batch) {
                texts.add(item.getTitle() + (item.getSummary() != null ? " " + item.getSummary() : ""));
            }
            List<float[]> vectors = embeddingService.embedBatch(texts);
            if (vectors == null) break; // 推理失败：保持剩余为空，聚类走词面
            Integer batchDone = txTemplate.execute(status -> {
                int c = 0;
                for (int i = 0; i < batch.size() && i < vectors.size(); i++) {
                    NewsItem item = batch.get(i);
                    item.setEmbedding(EmbeddingService.toBytes(vectors.get(i)));
                    newsItemRepository.updateEmbedding(item.getId(), item.getEmbedding());
                    c++;
                }
                return c;
            });
            done += batchDone != null ? batchDone : 0;
        }
        log.info("EVENT: 向量回填完成 {}/{} 条，耗时 {}ms", done, missing.size(),
                System.currentTimeMillis() - start);
        return done;
    }
}
