package com.mohong.newsmap.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * HTTP 采集通道：直连 RSS（XML 解析）+ rss2json 代理降级 + 按主机熔断 + 代理限流冷却。
 * 直连失败熔断（按主机隔离）：Google News 在本机常年不可达，连续失败后 30 分钟内不再直连；
 * 但 NPR/France24 这些能直连的源不能被 Google 的失败连带熔断，所以按 host 分别记账。
 */
@Service
public class HttpFetchChannel {

    private static final Logger log = LoggerFactory.getLogger(HttpFetchChannel.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    /** 每个 host 连续失败计数 / 熔断截止时间 / 累计熔断次数（递增退避档位） */
    private final Map<String, Integer> directFailStreak = new ConcurrentHashMap<>();
    private final Map<String, Long> directBlockedUntil = new ConcurrentHashMap<>();
    private final Map<String, Integer> directBlockCount = new ConcurrentHashMap<>();

    /** rss2json 限流标志（由 fetchViaRssProxy 置位，loadFeed 据此退避） */
    private final AtomicBoolean proxyRateLimited = new AtomicBoolean(false);

    /** 代理限流冷却截止时间：冷却期内不再请求代理，省掉每轮 90 秒的无谓等待 */
    private volatile long proxyCooldownUntil = 0L;

    /** 最近一次 HTTP 状态码：httpGet 返回 null 时上层据此区分「限流」与「网络不通」 */
    private volatile int lastHttpStatus = 0;

    /** 最近一次非 200 响应的报文体前 300 字符：用于区分「突发限流」与「账户额度用满」 */
    private volatile String lastErrorBody = "";

    @Value("${rss.request-timeout-ms:15000}")
    private int requestTimeoutMs;

    /** 直连 Google News RSS 开关；false 时仅走 rss2json 代理 */
    @Value("${rss.direct-enabled:true}")
    private boolean directEnabled;

    /** rss2json 可选 API Key：免费额度对突发请求限流，配置后不再触发 */
    @Value("${rss.proxy-api-key:}")
    private String proxyApiKey;

    /** 命中限流后的退避时长（毫秒） */
    @Value("${rss.rate-limit-pause-ms:90000}")
    private long rateLimitPauseMs;

    private final FetchHealthService health;

    public HttpFetchChannel(FetchHealthService health) {
        this.health = health;
    }

    /** 最近一次 HTTP 状态码（失败记账用） */
    public int lastHttpStatus() {
        return lastHttpStatus;
    }

    /**
     * 取一个 Feed：直连优先，失败降级代理。
     *
     * 两个实测出来的坑：
     *  - Google News 在本机常年不可达，每个源干等 15 秒超时会把一整轮拖到 6 分钟以上，
     *    所以直连连续失败 2 次就熔断 30 分钟，本轮直接用代理；
     *  - rss2json 免费额度对突发请求限流（返回 "converting new feeds in a very short period"），
     *    一旦命中就退避 90 秒重试一次，仍失败则结束本轮，避免把剩余源全部撞死。
     */
    public List<RssItem> loadFeed(String rssUrl, String name) {
        String host = hostOf(rssUrl);
        boolean blocked = System.currentTimeMillis() < directBlockedUntil.getOrDefault(host, 0L);
        if (directEnabled && !blocked) {
            List<RssItem> direct = fetchDirectRss(rssUrl, name);
            if (direct != null) {
                directFailStreak.remove(host);
                directBlockCount.remove(host);
                return direct;
            }
            int streak = directFailStreak.merge(host, 1, Integer::sum);
            boolean proxyUsable = System.currentTimeMillis() >= proxyCooldownUntil;
            // 代理不可用时没有降级路径，再试第二次只是白等一个连接超时（约 20 秒/轮），
            // 所以首次失败就熔断；代理可用时仍按「连续失败 2 次」判定，避免偶发抖动误熔断。
            if (streak >= 2 || !proxyUsable) {
                int n = directBlockCount.merge(host, 1, Integer::sum);
                long span = directBlockSpan(n);
                directBlockedUntil.put(host, System.currentTimeMillis() + span);
                log.warn("PRTS FETCH: {} 直连失败（连续第 {} 次，代理{}），跳过该源 {} 分钟",
                        host, n, proxyUsable ? "可用" : "不可用", span / 60_000);
            }
        }

        String proxyUrl = buildProxyUrl(rssUrl);
        if (System.currentTimeMillis() < proxyCooldownUntil) {
            // 限流冷却期内直接跳过，避免每个源都白等一次退避
            return null;
        }
        List<RssItem> items = fetchViaRssProxy(proxyUrl, name);
            if (items == null && proxyRateLimited.get()) {
                log.warn("PRTS FETCH: rss2json 限流，退避 {} 秒后重试", rateLimitPauseMs / 1000);
                sleepQuietly(rateLimitPauseMs);
                proxyRateLimited.set(false);
                items = fetchViaRssProxy(proxyUrl, name);
                if (items == null && proxyRateLimited.get()) {
                    log.warn("PRTS FETCH: rss2json 限流未解除，冷却 10 分钟（期间只跳过代理降级，不影响直连与其它通道）");
                    proxyCooldownUntil = System.currentTimeMillis() + 10 * 60_000L;
                    health.reportProxyCooldownUntil(proxyCooldownUntil);
                }
            }
        return items;
    }

    private String buildProxyUrl(String rssUrl) {
        String url = "https://api.rss2json.com/v1/api.json?rss_url="
                + URLEncoder.encode(rssUrl, StandardCharsets.UTF_8);
        if (proxyApiKey != null && !proxyApiKey.isBlank()) {
            url += "&api_key=" + URLEncoder.encode(proxyApiKey, StandardCharsets.UTF_8);
        }
        return url;
    }

    /** 直连熔断时长：30 分钟起步，连续熔断递增到 2 小时、6 小时封顶（包私有静态，便于单测） */
    static long directBlockSpan(int consecutiveBlocks) {
        if (consecutiveBlocks <= 1) return 30 * 60_000L;
        if (consecutiveBlocks == 2) return 2 * 60 * 60_000L;
        return 6 * 60 * 60_000L;
    }

    static void sleepQuietly(long ms) {
        if (ms <= 0) return;
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static String hostOf(String url) {
        try {
            String host = URI.create(url).getHost();
            return host == null ? url : host;
        } catch (Exception e) {
            return url;
        }
    }

    /**
     * 直连 Google News RSS（XML 解析）。
     * 返回条目列表；网络失败或解析异常返回 null（由调用方降级到代理）。
     */
    private List<RssItem> fetchDirectRss(String rssUrl, String systemCountryCode) {
        try {
            String xml = httpGet(rssUrl);
            if (xml == null || xml.isEmpty()) {
                log.warn("PRTS FETCH: 直连 RSS 返回空 (feed={})，准备降级到 rss2json", systemCountryCode);
                return null;
            }

            DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
            // XXE 防护：禁用 DTD 与外部实体
            dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            dbf.setFeature("http://xml.org/sax/features/external-general-entities", false);
            dbf.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            dbf.setXIncludeAware(false);
            dbf.setExpandEntityReferences(false);

            Document doc = dbf.newDocumentBuilder().parse(new InputSource(new StringReader(RssTextUtil.sanitizeXml(xml))));
            NodeList itemNodes = doc.getElementsByTagName("item");

            List<RssItem> result = new ArrayList<>();
            for (int i = 0; i < itemNodes.getLength(); i++) {
                Element el = (Element) itemNodes.item(i);
                String title = RssTextUtil.textOf(el, "title");
                if (title.isEmpty()) continue;
                // RDF（RSS 1.0，如 AllAfrica）没有 pubDate，日期在 dc:date 里（ISO 8601），
                // parsePubDate 的 IS0_DATE_TIME 分支能直接解析
                String pubDate = RssTextUtil.textOf(el, "pubDate");
                if (pubDate.isEmpty()) pubDate = RssTextUtil.textOf(el, "dc:date");
                result.add(new RssItem(title, RssTextUtil.textOf(el, "link"),
                        pubDate, RssTextUtil.textOf(el, "description")));
            }

            if (result.isEmpty()) {
                log.warn("PRTS FETCH: 直连 RSS Feed 无条目 (feed={})", systemCountryCode);
            }
            return result;
        } catch (Exception e) {
            log.warn("PRTS FETCH: 直连 RSS 采集 {} 失败 - {}，准备降级到 rss2json", systemCountryCode, e.getMessage());
            return null;
        }
    }

    /**
     * 通过 rss2json.com 代理获取（降级通道）。
     * 返回 JSON：{ "status": "ok", "items": [{ "title", "pubDate", "link", "description" }] }
     * 失败返回 null；命中限流时置位 proxyRateLimited 供调用方退避。
     */
    private List<RssItem> fetchViaRssProxy(String proxyUrl, String systemCountryCode) {
        try {
            String json = httpGet(proxyUrl);
            if (json == null) {
                // 429 有两种成因，处理方式完全不同：
                //  ① 突发限流（短时间请求太密）→ 退避后能恢复；
                //  ② 免费档「可用的 feed 数量」用满 → 任何 feed 都 429，退避无用，只能长期停用。
                if (lastHttpStatus == 429) {
                    String body = lastErrorBody == null ? "" : lastErrorBody;
                    if (body.contains("available feeds")) {
                        proxyRateLimited.set(false);
                        proxyCooldownUntil = System.currentTimeMillis() + 6 * 60 * 60 * 1000L;
                        health.reportProxyCooldownUntil(proxyCooldownUntil);
                        log.warn("PRTS FETCH: rss2json 免费档 feed 名额已用满，代理通道停用 6 小时"
                                + "（直连与 GDELT 不受影响；升级套餐或换账号才能恢复多源代理）");
                        return null;
                    }
                    proxyRateLimited.set(true);
                    log.warn("PRTS FETCH: rss2json 限流 (429)，feed={}", systemCountryCode);
                } else {
                    log.warn("PRTS FETCH: RSS 代理请求返回空 (feed={}, status={})",
                            systemCountryCode, lastHttpStatus);
                }
                return null;
            }

            JsonNode root = MAPPER.readTree(json);
            if (!"ok".equals(root.path("status").asText(""))) {
                String message = root.path("message").asText("unknown");
                if (message.toLowerCase().contains("short period") || message.toLowerCase().contains("api key")) {
                    proxyRateLimited.set(true);
                }
                log.warn("PRTS FETCH: rss2json 返回错误 (feed={}) - {}", systemCountryCode, message);
                return null;
            }

            JsonNode items = root.path("items");
            if (!items.isArray() || items.isEmpty()) {
                log.warn("PRTS FETCH: rss2json Feed 无条目 (feed={})", systemCountryCode);
                return null;
            }

            List<RssItem> result = new ArrayList<>();
            for (JsonNode item : items) {
                String title = item.path("title").asText("");
                if (title.isEmpty()) continue;
                result.add(new RssItem(title, item.path("link").asText(""),
                        item.path("pubDate").asText(""), item.path("description").asText("")));
            }
            return result;
        } catch (Exception e) {
            log.warn("PRTS FETCH: RSS 代理采集 {} 失败 - {}", systemCountryCode, e.getMessage());
            return null;
        }
    }

    String httpGet(String urlStr) {
        return httpGet(urlStr, requestTimeoutMs);
    }

    String httpGet(String urlStr, int timeoutMs) {
        HttpURLConnection conn = null;
        lastHttpStatus = 0;
        try {
            URI uri = new URI(urlStr);
            conn = (HttpURLConnection) uri.toURL().openConnection();
            conn.setConnectTimeout(timeoutMs);
            conn.setReadTimeout(timeoutMs);
            conn.setRequestProperty("User-Agent", "PRTS-NewsMap/1.0 (RSS Reader)");

            int responseCode = conn.getResponseCode();
            lastHttpStatus = responseCode;
            if (responseCode != 200) {
                // 429 与其它非 200 一并走 finally 释放连接，避免长期运行堆积半开连接；
                // 但要点亮报文体，rss2json 的「突发限流」和「免费档 feed 名额用满」都返回 429，
                // 只能靠 message 区分（前者退避后能恢复，后者永远不可用）。
                lastErrorBody = readErrorBody(conn);
                log.warn("PRTS FETCH: HTTP {} (url={})", responseCode, urlStr.substring(0, Math.min(80, urlStr.length())));
                return null;
            }

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line).append("\n");
                }
                return sb.toString();
            }
        } catch (Exception e) {
            log.warn("PRTS FETCH: HTTP 请求失败 - {}", e.getMessage());
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    /** 读取错误响应体（最多 300 字节），失败返回空串 */
    private static String readErrorBody(HttpURLConnection conn) {
        try (java.io.InputStream es = conn.getErrorStream()) {
            if (es == null) return "";
            return new String(es.readNBytes(300), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }
}
