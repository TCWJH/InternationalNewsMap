package com.mohong.newsmap.config;

import com.mohong.newsmap.repository.NewsEventRepository;
import com.mohong.newsmap.repository.NewsItemRepository;
import com.mohong.newsmap.service.EventClusterService;
import com.mohong.newsmap.service.NewsFetchService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * 启动时的事件聚类回填：库里存在「尚未归入事件」的新闻时，后台线程做一次全量重建。
 *
 * 为什么不在启动流程里同步执行：全量重建需要遍历数千条新闻并逐条匹配，
 * 会拖慢应用启动；放到单独线程里，Web 服务先可用，事件树随后就绪。
 *
 * 为什么要等采集空闲（01:17 实测教训）：定时采集首轮随启动立即开跑，
 * 重建若同时执行会与采集抢 news_item 行锁，采集 insert 等锁 50 秒超时、整轮报废。
 * 现在重建已拆成短事务（见 rebuildAll），但礼让一轮采集仍是零成本的更优解。
 */
@Component
public class EventBackfillRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(EventBackfillRunner.class);
    /** 最长礼让等待：采集轮一般 2~4 分钟，10 分钟还不停说明有异常，照常继续（短事务下也安全） */
    private static final long MAX_WAIT_MS = 10 * 60_000L;
    private static final long POLL_INTERVAL_MS = 15_000L;

    private final EventClusterService eventClusterService;
    private final NewsItemRepository newsItemRepository;
    private final NewsEventRepository eventRepository;
    private final NewsFetchService newsFetchService;

    public EventBackfillRunner(EventClusterService eventClusterService,
                               NewsItemRepository newsItemRepository,
                               NewsEventRepository eventRepository,
                               NewsFetchService newsFetchService) {
        this.eventClusterService = eventClusterService;
        this.newsItemRepository = newsItemRepository;
        this.eventRepository = eventRepository;
        this.newsFetchService = newsFetchService;
    }

    @Override
    public void run(ApplicationArguments args) {
        long unlinked = newsItemRepository.countActiveWithoutEvent();
        long events = eventRepository.count();
        if (unlinked == 0) {
            log.info("EVENT: 存量新闻均已归入事件（事件总数 {}），无需回填", events);
            return;
        }

        log.info("EVENT: 检测到 {} 条新闻尚未归入事件，启动后台回填（事件总数 {}）", unlinked, events);
        Thread worker = new Thread(() -> {
            try {
                waitForFetchIdle();
                eventClusterService.rebuildAll();
            } catch (Exception e) {
                log.error("EVENT: 回填失败 - {}", e.getMessage(), e);
            }
        }, "event-backfill");
        worker.setDaemon(true);
        worker.start();
    }

    /** 等当前采集轮跑完再开始重建，避免两边抢 news_item 行锁 */
    private void waitForFetchIdle() {
        long deadline = System.currentTimeMillis() + MAX_WAIT_MS;
        while (newsFetchService.isFetching() && System.currentTimeMillis() < deadline) {
            try {
                Thread.sleep(POLL_INTERVAL_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
        if (newsFetchService.isFetching()) {
            log.warn("EVENT: 等待采集空闲超时（{} 分钟），继续执行重建（已拆短事务，可安全并行）", MAX_WAIT_MS / 60_000);
        }
    }
}
