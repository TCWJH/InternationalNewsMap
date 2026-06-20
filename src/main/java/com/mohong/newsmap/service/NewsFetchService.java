package com.mohong.newsmap.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mohong.newsmap.dto.CreateNewsRequest;
import com.mohong.newsmap.repository.NewsItemRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * 新闻采集服务：通过 rss2json.com 代理获取 Google News RSS 数据。
 * 解决中国大陆无法直接访问 Google 服务的问题。
 * 每 30 分钟执行一次，自动识别国家/分类/严重度并入库。
 */
@Service
public class NewsFetchService {

    private static final Logger log = LoggerFactory.getLogger(NewsFetchService.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Value("${rss.fetch-interval:1800000}")
    private long fetchInterval;

    @Value("${rss.max-entries-per-feed:10}")
    private int maxEntriesPerFeed;

    @Value("${rss.request-timeout-ms:15000}")
    private int requestTimeoutMs;

    @Value("${rss.delay-between-feeds-ms:2000}")
    private int delayBetweenFeedsMs;

    private final NewsItemRepository newsItemRepository;
    private final NewsService newsService;

    /**
     * RSS Feed 配置：国家代码 + Google News RSS 参数
     * key: 系统国家代码, value: [ISO 2位大写, 搜索关键词模板]
     *
     * Google News RSS URL 格式:
     *   https://news.google.com/rss/search?q={keyword}&hl=en&gl={ISO}&ceid={ISO}:en
     * 通过 rss2json.com 代理:
     *   https://api.rss2json.com/v1/api.json?rss_url={encoded_google_rss_url}
     */
    private static final Map<String, String[]> RSS_COUNTRY_MAP = new LinkedHashMap<>();
    static {
        RSS_COUNTRY_MAP.put("CHINA",      new String[]{"CN", "China"});
        RSS_COUNTRY_MAP.put("USA",        new String[]{"US", "United States"});
        RSS_COUNTRY_MAP.put("RUSSIA",     new String[]{"RU", "Russia"});
        RSS_COUNTRY_MAP.put("JAPAN",      new String[]{"JP", "Japan"});
        RSS_COUNTRY_MAP.put("INDIA",      new String[]{"IN", "India"});
        RSS_COUNTRY_MAP.put("SOUTHKOREA", new String[]{"KR", "South Korea"});
        RSS_COUNTRY_MAP.put("GERMANY",    new String[]{"DE", "Germany"});
        RSS_COUNTRY_MAP.put("FRANCE",     new String[]{"FR", "France"});
        RSS_COUNTRY_MAP.put("UK",         new String[]{"GB", "United Kingdom"});
        RSS_COUNTRY_MAP.put("ITALY",      new String[]{"IT", "Italy"});
        RSS_COUNTRY_MAP.put("SPAIN",      new String[]{"ES", "Spain"});
        RSS_COUNTRY_MAP.put("BRAZIL",     new String[]{"BR", "Brazil"});
        RSS_COUNTRY_MAP.put("CANADA",     new String[]{"CA", "Canada"});
        RSS_COUNTRY_MAP.put("MEXICO",     new String[]{"MX", "Mexico"});
        RSS_COUNTRY_MAP.put("AUSTRALIA",  new String[]{"AU", "Australia"});
        RSS_COUNTRY_MAP.put("SAUDI",      new String[]{"SA", "Saudi Arabia"});
        RSS_COUNTRY_MAP.put("TURKEY",     new String[]{"TR", "Turkey"});
        RSS_COUNTRY_MAP.put("EGYPT",      new String[]{"EG", "Egypt"});
        RSS_COUNTRY_MAP.put("SOUTHAFRICA",new String[]{"ZA", "South Africa"});
        RSS_COUNTRY_MAP.put("ARGENTINA",  new String[]{"AR", "Argentina"});
        RSS_COUNTRY_MAP.put("INDONESIA",  new String[]{"ID", "Indonesia"});
    }

    /** 新闻关键词 → 分类标签 */
    private static final String[][] TAG_KEYWORDS = {
        {"TECH", "tech|ai |chip|cyber|digital|quantum|semiconductor|software|internet|data|robot|algorithm|blockchain|科技|技术|人工智能"},
        {"ENERGY", "energy|climate|oil|gas|renewable|carbon|nuclear|solar|wind|fossil|petrol|能源|气候|石油|天然气"},
        {"ECONOMY", "economy|trade|market|gdp|inflation|stock|bank|finance|currency|tariff|investment|经济|贸易|市场|金融"}
    };

    /** 严重度关键词 */
    private static final String[][] SEVERITY_KEYWORDS = {
        {"CRIT", "war|attack|crisis|emergency|strike|invasion|explosion|terror|kill|death|nuclear|战争|袭击|恐怖|爆炸"},
        {"WARN", "warning|tension|sanction|dispute|conflict|threat|protest|riot|fraud|紧张|制裁|冲突|抗议"}
    };

    public NewsFetchService(NewsItemRepository newsItemRepository, NewsService newsService) {
        this.newsItemRepository = newsItemRepository;
        this.newsService = newsService;
    }

    /**
     * 每 30 分钟采集一次
     */
    @Scheduled(fixedRateString = "${rss.fetch-interval:1800000}")
    public void fetchNewsPeriodically() {
        log.info("PRTS FETCH: 开始 RSS 定时采集...");
        int total = 0;

        for (Map.Entry<String, String[]> entry : RSS_COUNTRY_MAP.entrySet()) {
            String systemCode = entry.getKey();
            String isoUpper = entry.getValue()[0];
            String keyword = entry.getValue()[1];

            // 构建通过 rss2json.com 代理的 Google News RSS URL
            String googleRssUrl = "https://news.google.com/rss/search?q="
                    + URLEncoder.encode(keyword, StandardCharsets.UTF_8)
                    + "&hl=en&gl=" + isoUpper + "&ceid=" + isoUpper + ":en";
            String proxyUrl = "https://api.rss2json.com/v1/api.json?rss_url="
                    + URLEncoder.encode(googleRssUrl, StandardCharsets.UTF_8);

            int count = fetchFromRssProxy(proxyUrl, systemCode);
            total += count;

            // 不同国家请求间隔
            try { Thread.sleep(delayBetweenFeedsMs); } catch (InterruptedException ignored) {}
        }

        log.info("PRTS FETCH: RSS 采集完成，共新增 {} 条新闻", total);
    }

    /**
     * 通过 rss2json.com 代理获取 Google News RSS 数据
     * 返回 JSON 格式：{ "status": "ok", "items": [{ "title": "...", "pubDate": "...", "link": "...", "description": "..." }] }
     */
    @Transactional
    public int fetchFromRssProxy(String proxyUrl, String systemCountryCode) {
        try {
            String json = httpGet(proxyUrl);
            if (json == null) {
                log.warn("PRTS FETCH: RSS 代理请求返回空 (country={})", systemCountryCode);
                return 0;
            }

            JsonNode root = MAPPER.readTree(json);
            String status = root.path("status").asText("");

            if (!"ok".equals(status)) {
                log.warn("PRTS FETCH: rss2json 返回错误 (country={}) - {}", systemCountryCode, root.path("message").asText("unknown"));
                return 0;
            }

            JsonNode items = root.path("items");
            if (!items.isArray() || items.isEmpty()) {
                log.warn("PRTS FETCH: RSS Feed 无条目 (country={})", systemCountryCode);
                return 0;
            }

            int count = 0;
            int processed = 0;
            for (JsonNode item : items) {
                if (processed >= maxEntriesPerFeed) break;
                processed++;

                String title = item.path("title").asText("");
                if (title.isEmpty()) continue;

                // 去除标题末尾的来源标识
                title = normalizeTitle(title);
                if (title.length() > 497) title = title.substring(0, 497) + "...";

                // 去重
                if (newsItemRepository.existsByTitle(title)) continue;

                // 时间解析
                String pubDate = item.path("pubDate").asText("");
                String timeDesc = formatTimeDesc(pubDate);

                // 获取描述用于关键词检测
                String description = item.path("description").asText("");

                String combinedText = title + " " + description;
                String tag = detectTag(combinedText);
                String severity = detectSeverity(combinedText);

                String link = item.path("link").asText("");
                if (link.length() > 1000) link = link.substring(0, 1000);

                CreateNewsRequest request = new CreateNewsRequest();
                request.setCountryCode(systemCountryCode);
                request.setTitle(title);
                request.setTimeDesc(timeDesc);
                request.setTag(tag);
                request.setSeverity(severity);
                request.setSourceUrl(link);

                try {
                    newsService.createNews(request);
                    count++;
                } catch (IllegalArgumentException e) {
                    log.warn("PRTS FETCH: 创建新闻失败 (country={}) - {}", systemCountryCode, e.getMessage());
                }
            }

            if (count > 0) {
                log.info("PRTS FETCH: {} 新增 {} 条新闻", systemCountryCode, count);
            }
            return count;

        } catch (Exception e) {
            log.warn("PRTS FETCH: RSS 采集 {} 失败 - {}", systemCountryCode, e.getMessage());
            return 0;
        }
    }

    // ============ 工具方法 ============

    private String httpGet(String urlStr) {
        try {
            URI uri = new URI(urlStr);
            HttpURLConnection conn = (HttpURLConnection) uri.toURL().openConnection();
            conn.setConnectTimeout(requestTimeoutMs);
            conn.setReadTimeout(requestTimeoutMs);
            conn.setRequestProperty("User-Agent", "PRTS-NewsMap/1.0 (RSS Reader)");

            int responseCode = conn.getResponseCode();
            if (responseCode == 429) {
                log.warn("PRTS FETCH: 收到 429 速率限制响应，跳过");
                return null;
            }
            if (responseCode != 200) {
                log.warn("PRTS FETCH: HTTP {} (url={})", responseCode, urlStr.substring(0, Math.min(80, urlStr.length())));
                return null;
            }

            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append("\n");
            }
            reader.close();
            conn.disconnect();
            return sb.toString();
        } catch (Exception e) {
            log.warn("PRTS FETCH: HTTP 请求失败 - {}", e.getMessage());
            return null;
        }
    }

    private String normalizeTitle(String title) {
        String normalized = title.trim();
        int lastDash = normalized.lastIndexOf(" - ");
        if (lastDash > 0 && (normalized.length() - lastDash - 3) <= 30) {
            normalized = normalized.substring(0, lastDash).trim();
        }
        return normalized;
    }

    /**
     * 解析 rss2json 返回的 pubDate 格式: "2026-06-11 12:26:29"
     */
    private String formatTimeDesc(String pubDate) {
        if (pubDate == null || pubDate.isEmpty()) return "刚刚";
        try {
            // rss2json 格式: "YYYY-MM-DD HH:mm:ss"
            LocalDateTime published = LocalDateTime.parse(pubDate, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
            long minutes = ChronoUnit.MINUTES.between(published, LocalDateTime.now());
            if (minutes < 1) return "刚刚";
            if (minutes < 60) return minutes + "分钟前";
            long hours = minutes / 60;
            if (hours < 24) return hours + "小时前";
            long days = hours / 24;
            if (days < 30) return days + "天前";
            return "30天前+";
        } catch (Exception e) {
            // 尝试 ISO 格式回退
            try {
                LocalDateTime published = LocalDateTime.parse(pubDate, DateTimeFormatter.ISO_DATE_TIME);
                long minutes = ChronoUnit.MINUTES.between(published, LocalDateTime.now());
                if (minutes < 1) return "刚刚";
                if (minutes < 60) return minutes + "分钟前";
                long hours = minutes / 60;
                if (hours < 24) return hours + "小时前";
                long days = hours / 24;
                if (days < 30) return days + "天前";
                return "30天前+";
            } catch (Exception e2) {
                return "刚刚";
            }
        }
    }

    private String detectTag(String text) {
        String t = text.toUpperCase();
        for (String[] mapping : TAG_KEYWORDS) {
            String[] keywords = mapping[1].split("\\|");
            for (String kw : keywords) {
                if (t.contains(kw.toUpperCase())) return mapping[0];
            }
        }
        return "ECONOMY";
    }

    private String detectSeverity(String text) {
        String t = text.toUpperCase();
        for (String[] mapping : SEVERITY_KEYWORDS) {
            String[] keywords = mapping[1].split("\\|");
            for (String kw : keywords) {
                if (t.contains(kw.toUpperCase())) return mapping[0];
            }
        }
        return "STBL";
    }
}
