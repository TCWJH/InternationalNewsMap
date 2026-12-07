package com.mohong.newsmap.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 新闻采集编排服务：每 30 分钟一轮，依次执行三条通道——
 * ① 媒体源直连（NPR/France24…，真实摘要，归属国需推断）；
 * ② GDELT 主聚合层（全球 21 国覆盖，sourcecountry 直接标注，无摘要）；
 * ③ Google News 直连 → rss2json（补充/兜底）。
 * HTTP/熔断细节见 {@link HttpFetchChannel}，GDELT 节流熔断见 {@link GdeltChannel}，
 * 分类/判级/落库见 {@link NewsItemProcessor}。
 *
 * 注意：中国大陆网络环境下 news.google.com 通常不可直连，直连失败会自动
 * 走 rss2json 代理（rss.direct-enabled: false 可强制只用代理）。
 */
@Service
public class NewsFetchService {

    private static final Logger log = LoggerFactory.getLogger(NewsFetchService.class);

    /** 采集任务互斥锁：单轮接近 interval 时防止下一轮重叠执行 */
    private final AtomicBoolean fetching = new AtomicBoolean(false);

    /** 是否有采集轮在跑（EventBackfillRunner 启动回填前据此避让） */
    public boolean isFetching() {
        return fetching.get();
    }

    /**
     * 国家源轮转游标：每轮起点后移一位，让额度紧张时段由不同国家轮流出头，
     * 避免固定从 CHINA 开始、排尾的国家在通道不稳时总吃亏。
     */
    private int nextCountryStart = 0;

    @Value("${rss.delay-between-feeds-ms:2000}")
    private int delayBetweenFeedsMs;

    /** 媒体源（全球新闻）开关：这些源自带真实摘要，是详情页摘要与聚类词元的主要来源 */
    @Value("${rss.global-feeds-enabled:true}")
    private boolean globalFeedsEnabled;

    private final HttpFetchChannel http;
    private final GdeltChannel gdelt;
    private final NewsItemProcessor processor;
    private final FetchHealthService health;

    public NewsFetchService(HttpFetchChannel http, GdeltChannel gdelt,
                            NewsItemProcessor processor, FetchHealthService health) {
        this.http = http;
        this.gdelt = gdelt;
        this.processor = processor;
        this.health = health;
    }

    /**
     * 每 30 分钟采集一次。三条通道按优先级依次执行，任何一段失败都不影响另一段。
     */
    @Scheduled(fixedRateString = "${rss.fetch-interval:1800000}")
    public void fetchNewsPeriodically() {
        if (!fetching.compareAndSet(false, true)) {
            log.warn("PRTS FETCH: 上一轮采集尚未结束，跳过本轮");
            return;
        }
        try {
            log.info("PRTS FETCH: 开始 RSS 定时采集...");
            health.beginRound();
            processor.beginRound();
            // 媒体源先跑：它们直连可达、带真实摘要，不该被其它通道的限流拖累。
            // 三个通道互相独立：任一通道的限流/失败只影响自己
            //（rss2json 冷却走 HttpFetchChannel 的 proxyCooldownUntil，直连熔断走 per-host 状态），
            // 不存在"某通道限流就提前结束整轮"的逻辑——那会把好通道一起杀掉。
            int mediaNew = globalFeedsEnabled ? fetchGlobalFeeds() : 0;
            int gdeltNew = fetchGdeltFeeds();
            int countryNew = fetchCountryFeeds();
            log.info("PRTS FETCH: RSS 采集完成，共新增 {} 条新闻", mediaNew + gdeltNew + countryNew);
            health.endRound(mediaNew, gdeltNew, countryNew);
        } finally {
            // 轮末汇总广播：本轮有新增就推一条 batch，没有就什么都不推。
            // 放在 finally 里，保证中途异常也能把已入库的那部分通知出去。
            try {
                processor.finishRound();
            } catch (Exception e) {
                log.warn("PRTS FETCH: 轮末广播失败 - {}", e.getMessage());
            }
            fetching.set(false);
        }
    }

    /**
     * GDELT 主聚合层：按国家（FIPS 码）全量拉取最近 24 小时的英文报道。
     * 国家归属由 GDELT 的 sourcecountry 直接给出（可信度高于标题推断），跳过 CountryInference。
     * 官方限流 1 次/5 秒 → 21 国约 2 分钟跑完一轮；命中 429 则整条通道熔断 30 分钟
     * （封锁期内再请求会重置封锁时钟，重试只会更糟），
     * 因为限流是全局的，逐国退避 90 秒没有任何意义。
     */
    private int fetchGdeltFeeds() {
        if (gdelt.blocked()) {
            log.info("PRTS FETCH: GDELT 通道熔断中，本轮跳过");
            return 0;
        }
        int total = 0;
        int failed = 0;
        for (Map.Entry<String, String[]> entry : FetchFeedConfig.RSS_COUNTRY_MAP.entrySet()) {
            String systemCode = entry.getKey();
            List<RssItem> items = gdelt.fetchCountry(systemCode, entry.getValue()[2]);
            if (items == null) {
                failed++;
                health.recordFailure("GDELT", http.lastHttpStatus());
                if (gdelt.blocked()) break; // 已熔断，停止本轮
                continue;
            }
            health.recordSuccess("GDELT");
            total += processor.processItems(items, systemCode);
        }
        if (total > 0 || failed > 0) {
            log.info("PRTS FETCH: GDELT 通道完成，新增 {} 条（失败 {} 国）", total, failed);
        }
        // world 流：按国家通道跑完且未被熔断时，追加一次不带国家过滤的全量查询。
        // 每轮只多 1 个请求，与 21 个按国家请求共用同一节流与熔断状态。
        if (!gdelt.blocked()) {
            total += fetchGdeltWorld();
        }
        return total;
    }

    /**
     * GDELT world 流分流：sourcecountry 命中 21 国的进对应国家树（与按国家通道同语义）；
     * 其余（肯尼亚、坦桑尼亚这类非覆盖国）走 CountryInference 推断，推不出落 GLOBAL。
     * 这正是全球流的第二个上游：按国家通道永远够不到非覆盖国的报道。
     */
    private int fetchGdeltWorld() {
        List<WorldItem> items = gdelt.fetchWorld();
        if (items == null || items.isEmpty()) return 0;
        return routeWorldItems(items);
    }

    /** world 条目分流：sourcecountry 命中 21 国的按国家分组，其余进推断兜底 */
    private int routeWorldItems(List<WorldItem> items) {
        Map<String, List<RssItem>> byCode = new LinkedHashMap<>();
        List<RssItem> unmapped = new ArrayList<>();
        for (WorldItem wi : items) {
            String code = FetchFeedConfig.codeForGdeltCountry(wi.sourceCountry());
            if (code != null) {
                byCode.computeIfAbsent(code, k -> new ArrayList<>()).add(wi.item());
            } else {
                unmapped.add(wi.item());
            }
        }
        int total = 0;
        for (Map.Entry<String, List<RssItem>> e : byCode.entrySet()) {
            total += processor.processItems(e.getValue(), e.getKey());
        }
        if (!unmapped.isEmpty()) {
            // 推断得出来的（发稿国不在 21 国、但主体国在）进对应国家树；推不出的落全球流
            total += processor.processGlobalItems(unmapped, "GDELT·World");
        }
        return total;
    }

    /** 按国家抓 Google News：国家归属来自检索条件，最可靠的一条通道 */
    private int fetchCountryFeeds() {
        List<Map.Entry<String, String[]>> entries = new ArrayList<>(FetchFeedConfig.RSS_COUNTRY_MAP.entrySet());
        int n = entries.size();
        int start = Math.floorMod(nextCountryStart, n);
        int total = 0;
        int ok = 0;
        int failed = 0;

        for (int i = 0; i < n; i++) {
            int idx = (start + i) % n;
            Map.Entry<String, String[]> entry = entries.get(idx);
            String systemCode = entry.getKey();
            String isoUpper = entry.getValue()[0];
            String keyword = entry.getValue()[1];

            String googleRssUrl = "https://news.google.com/rss/search?q="
                    + java.net.URLEncoder.encode(keyword, java.nio.charset.StandardCharsets.UTF_8)
                    + "&hl=en&gl=" + isoUpper + "&ceid=" + isoUpper + ":en";

            List<RssItem> items = http.loadFeed(googleRssUrl, systemCode);
            if (items == null) {
                failed++;
                health.recordFailure("国家·" + systemCode, http.lastHttpStatus());
                // 失败也要间隔：429 立刻打下一个源只会把整轮全部撞死（实测 21 个源连挂）
                HttpFetchChannel.sleepQuietly(delayBetweenFeedsMs);
                continue;
            }
            ok++;
            health.recordSuccess("国家·" + systemCode);
            total += processor.processItems(items, systemCode);
            HttpFetchChannel.sleepQuietly(delayBetweenFeedsMs);
        }

        // 每轮起点后移一位：让额度紧张时段轮到不同国家出头（顺序无关，21 国每轮都会跑到）
        nextCountryStart = start + 1;
        health.reportCountryRound(ok, failed);

        if (failed > 0) {
            log.warn("PRTS FETCH: 国家源本轮 {} 个成功 / {} 个失败", ok, failed);
        }
        return total;
    }

    /** 抓媒体源：真实摘要 + 推断国家归属 */
    private int fetchGlobalFeeds() {
        int total = 0;
        for (String[] feed : FetchFeedConfig.GLOBAL_FEEDS) {
            List<RssItem> items = http.loadFeed(feed[1], feed[0]);
            if (items == null) {
                health.recordFailure("媒体·" + feed[0], http.lastHttpStatus());
                HttpFetchChannel.sleepQuietly(delayBetweenFeedsMs);
                continue;
            }
            health.recordSuccess("媒体·" + feed[0]);
            total += processor.processGlobalItems(items, feed[0]);
            HttpFetchChannel.sleepQuietly(delayBetweenFeedsMs);
        }
        return total;
    }
}
