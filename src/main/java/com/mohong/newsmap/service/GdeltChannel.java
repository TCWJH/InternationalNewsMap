package com.mohong.newsmap.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * GDELT 主聚合层通道：按国家（FIPS 码）与 world 全量两种查询，
 * 全局节流（官方限流 1 次/5 秒）与 429 递增熔断（30min → 2h → 6h）都在本类内记账。
 */
@Service
public class GdeltChannel {

    private static final Logger log = LoggerFactory.getLogger(GdeltChannel.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final String GDELT_API = "https://api.gdeltproject.org/api/v2/doc/doc";

    /** GDELT 官方限流 1 次/5 秒，本地按 8 秒节流（实测 6 秒仍会与共享出口 IP 的其它流量相撞） */
    private static final long GDELT_MIN_INTERVAL_MS = 8000L;

    /** GDELT 慢查询专用超时：实测响应常超 15 秒，全局超时会把可用国家误判为网络失败 */
    private static final int GDELT_TIMEOUT_MS = 30_000;

    /**
     * GDELT 429 基础熔断时长。
     * 注意：GDELT 封锁期内再次请求会【重置服务端封锁时钟】，所以探测频率本身决定恢复速度——
     * 固定 30 分钟探测恰好每半小时把服务端时钟拨回去一次，等于永远锁死（实测 01:47→02:58 三次探测后
     * 服务端封锁超过 1 小时未解）。因此实际熔断时长按连续 429 次数递增：30 分钟 → 2 小时 → 6 小时封顶，
     * 给服务端时钟留出真正的过期窗口。
     */
    private static final long GDELT_COOLDOWN_MS = 30 * 60_000L;
    private static final long GDELT_COOLDOWN_LEVEL2_MS = 2 * 60 * 60_000L;
    private static final long GDELT_COOLDOWN_LEVEL3_MS = 6 * 60 * 60_000L;

    /** GDELT 上次请求时间戳：全局节流（限流按 key/IP 计，不是按国家） */
    private volatile long gdeltLastRequestAt = 0L;

    /** GDELT 熔断：命中限流后整条通道暂停，避免每个国家白等一轮 */
    private volatile long gdeltBlockedUntil = 0L;

    /** GDELT 连续 429 计数：决定本次熔断时长档位；任何一次成功响应即清零 */
    private volatile int gdeltConsecutive429 = 0;

    private final HttpFetchChannel http;
    private final FetchHealthService health;

    public GdeltChannel(HttpFetchChannel http, FetchHealthService health) {
        this.http = http;
        this.health = health;
    }

    /** GDELT 通道是否处于熔断期 */
    public boolean blocked() {
        return System.currentTimeMillis() < gdeltBlockedUntil;
    }

    /**
     * 拉取单国 GDELT 文章列表。
     * 返回条目列表；无条目返回空列表；网络失败/限流/解析异常返回 null。
     * seendate（UTC 紧凑格式）原样放入 pubDate，由 parsePubDate 统一转东八区。
     */
    public List<RssItem> fetchCountry(String systemCode, String fips) {
        // 全局节流：限流按 IP 计，不管请求哪个国家都共用同一个间隔
        long wait = gdeltLastRequestAt + GDELT_MIN_INTERVAL_MS - System.currentTimeMillis();
        if (wait > 0) HttpFetchChannel.sleepQuietly(wait);

        String url = GDELT_API
                + "?query=" + URLEncoder.encode("sourcelang:eng sourcecountry:" + fips, StandardCharsets.UTF_8)
                + "&mode=artlist&maxrecords=20&format=json&sort=datedesc&timespan=1d";
        gdeltLastRequestAt = System.currentTimeMillis();
        String json = http.httpGet(url, GDELT_TIMEOUT_MS);
        if (json == null) {
            if (http.lastHttpStatus() == 429) {
                // 封锁期内探测会重置服务端封锁时钟，探测越频繁锁得越死：
                // 连续 429 递增熔断（30min → 2h → 6h），成功一次即清零
                int strikes = Math.min(++gdeltConsecutive429, 3);
                long cooldown = switch (strikes) {
                    case 1 -> GDELT_COOLDOWN_MS;
                    case 2 -> GDELT_COOLDOWN_LEVEL2_MS;
                    default -> GDELT_COOLDOWN_LEVEL3_MS;
                };
                gdeltBlockedUntil = System.currentTimeMillis() + cooldown;
                health.reportGdeltBlockedUntil(gdeltBlockedUntil);
                log.warn("PRTS FETCH: GDELT 限流 (429)，通道熔断 {} 分钟（连续第 {} 次）",
                        cooldown / 60_000, gdeltConsecutive429);
            } else {
                log.warn("PRTS FETCH: GDELT 请求失败 (country={}, status={})", systemCode, http.lastHttpStatus());
            }
            return null;
        }
        gdeltConsecutive429 = 0;

        try {
            return parseGdeltArticles(json, systemCode);
        } catch (Exception e) {
            log.warn("PRTS FETCH: GDELT 解析失败 (country={}) - {}", systemCode, e.getMessage());
            return null;
        }
    }

    /**
     * GDELT world 流：sourcelang:eng 全量查询（maxrecords=20，最近 24h）。
     * 返回条目（含 sourcecountry 发稿国）；失败返回 null，由调用方分流入库。
     * 429 不在此处累计熔断 strikes：按国家通道的计数器已经承担，双重计数会把熔断推得过狠。
     */
    public List<WorldItem> fetchWorld() {
        long wait = gdeltLastRequestAt + GDELT_MIN_INTERVAL_MS - System.currentTimeMillis();
        if (wait > 0) HttpFetchChannel.sleepQuietly(wait);

        String url = GDELT_API
                + "?query=" + URLEncoder.encode("sourcelang:eng", StandardCharsets.UTF_8)
                + "&mode=artlist&maxrecords=20&format=json&sort=datedesc&timespan=1d";
        gdeltLastRequestAt = System.currentTimeMillis();
        String json = http.httpGet(url, GDELT_TIMEOUT_MS);
        if (json == null) {
            log.warn("PRTS FETCH: GDELT world 查询失败 (status={})", http.lastHttpStatus());
            health.recordFailure("GDELT·World", http.lastHttpStatus());
            return null;
        }
        health.recordSuccess("GDELT·World");
        try {
            return parseGdeltWorldArticles(json);
        } catch (Exception e) {
            log.warn("PRTS FETCH: GDELT world 解析失败 - {}", e.getMessage());
            return null;
        }
    }

    /**
     * 解析 GDELT artlist 响应（包私有静态，便于单测）。
     * 低质过滤：标题 < 30 字符的直接丢弃（转载农场短标题垃圾文）。
     */
    static List<RssItem> parseGdeltArticles(String json, String systemCountryCode) throws Exception {
        JsonNode articles = MAPPER.readTree(json).path("articles");
        if (!articles.isArray() || articles.isEmpty()) {
            log.info("PRTS FETCH: GDELT 无条目 (country={})", systemCountryCode);
            return new ArrayList<>();
        }
        List<RssItem> result = new ArrayList<>();
        for (JsonNode a : articles) {
            String title = a.path("title").asText("").trim();
            if (title.length() < 30) continue;
            result.add(new RssItem(title,
                    a.path("url").asText(""),
                    a.path("seendate").asText(""),
                    ""));
        }
        return result;
    }

    /**
     * 解析 GDELT world 响应：与 {@link #parseGdeltArticles} 相同的低质过滤（标题 < 30 字符丢弃），
     * 额外保留 sourcecountry 供分流。
     */
    static List<WorldItem> parseGdeltWorldArticles(String json) throws Exception {
        JsonNode articles = MAPPER.readTree(json).path("articles");
        List<WorldItem> result = new ArrayList<>();
        if (!articles.isArray() || articles.isEmpty()) {
            return result;
        }
        for (JsonNode a : articles) {
            String title = a.path("title").asText("").trim();
            if (title.length() < 30) continue;
            result.add(new WorldItem(
                    new RssItem(title, a.path("url").asText(""),
                            a.path("seendate").asText(""), ""),
                    a.path("sourcecountry").asText("")));
        }
        return result;
    }
}
