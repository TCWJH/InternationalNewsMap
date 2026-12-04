package com.mohong.newsmap.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.HttpURLConnection;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * LLM 接入（OpenAI 兼容协议，默认硅基流动托管的免费 DeepSeek 模型）。
 *
 * 端点/模型/key 全部由 .env 决定（LLM_BASE_URL / LLM_MODEL / LLM_API_KEY），
 * 当前接入智谱 BigModel 的免费档 glm-4.5-flash（0 元，无需充值实名）；
 * 此前调研过：DeepSeek 官方 API 纯计费无免费档，硅基流动 2026 起免费模型也要求余额>0。
 * glm-4.5-flash 是推理模型：思考在 reasoning_content，最终答案在 content，
 * 只需给足 max_tokens（思考 150-400 token），content 非空即可正常解析。
 *
 * 三个落点（全部有模板降级，LLM 失败不影响主流程）：
 *  1. GENERAL 语义分类兜底（kNN 未命中后的第二道兜底，频率最高）
 *  2. 简报事件摘要（≥2 条报道的事件，替代标题拼接/TextRank）
 *  3. 周报叙述（每周一次，成本可忽略）
 *
 * 成本控制：每日调用上限（默认 300 次，远低于免费档 50K TPM 意味着每天
 * 即使 300 次长调用也绰绰有余）；key 未配置时整体停用。
 */
@Service
public class LLMService {

    private static final Logger log = LoggerFactory.getLogger(LLMService.class);

    /** R1 蒸馏模型输出带思考过程，交付前剥掉 */
    private static final String THINK_REGEX = "(?s)<think>.*?</think>";

    /** 连续失败阈值：达到后进入退避，避免对端持续 402/429 时每轮白打请求 */
    private static final int FAIL_THRESHOLD = 3;
    /** 常规熔断时长：30 分钟（429 限流/网络抖动这类自愈型故障） */
    private static final long COOLDOWN_MS = 30 * 60 * 1000L;
    /** 余额不足/欠费的熔断时长：这类故障不会自愈，退避久一些少刷日志 */
    private static final long BILLING_COOLDOWN_MS = 6 * 60 * 60 * 1000L;

    /** 分类允许的标签集合（与关键词表体系一致） */
    private static final Set<String> ALLOWED_TAGS = Set.of(
            "TECH", "ECONOMY", "ENERGY", "POLITICS", "HEALTH", "DEFENSE",
            "DISASTER", "JUSTICE", "SPORTS", "ENTERTAINMENT");

    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    @Value("${llm.base-url:https://api.siliconflow.cn/v1}")
    private String baseUrl;

    @Value("${llm.api-key:${LLM_API_KEY:}}")
    private String apiKey;

    @Value("${llm.model:deepseek-ai/DeepSeek-R1-0528-Qwen3-8B}")
    private String model;

    @Value("${llm.timeout-ms:30000}")
    private long timeoutMs;

    @Value("${llm.daily-cap:300}")
    private int dailyCap = 300;   // 字段默认值：单测直接 new 时 @Value 不注入，需有兜底

    /** 每日调用计数：跨天自动清零 */
    private final AtomicReference<String> counterDate = new AtomicReference<>("");
    private final AtomicInteger callsToday = new AtomicInteger(0);

    /** 连续失败计数与熔断截止时间（0 表示未熔断） */
    private final AtomicInteger consecutiveFailures = new AtomicInteger(0);
    private final AtomicReference<String> lastError = new AtomicReference<>("");
    private volatile long cooldownUntil = 0L;

    /** 启动时打印一次接入配置（不含 key 明文），便于确认 .env 是否生效 */
    @jakarta.annotation.PostConstruct
    void logConfig() {
        log.info("LLM: 端点={} 模型={} key={} 日上限={}",
                baseUrl, model, (apiKey == null || apiKey.isBlank()) ? "未配置" : "已配置", dailyCap);
    }

    /** 是否可用：有 key 且今日额度未满 */
    public boolean available() {
        if (apiKey == null || apiKey.isBlank()) return false;
        if (System.currentTimeMillis() < cooldownUntil) return false;
        String today = LocalDate.now().toString();
        counterDate.compareAndSet(counterDate.get(), today);
        if (!today.equals(counterDate.get())) {
            counterDate.set(today);
            callsToday.set(0);
        }
        return callsToday.get() < dailyCap;
    }

    /** 今日已调用次数（健康度面板展示用） */
    public int callsToday() {
        return callsToday.get();
    }

    /** 熔断剩余秒数（未熔断返回 0） */
    public long cooldownRemainingSeconds() {
        long remain = cooldownUntil - System.currentTimeMillis();
        return remain > 0 ? remain / 1000 : 0;
    }

    /** 状态说明：供健康度面板直接展示 */
    public String statusNote() {
        if (apiKey == null || apiKey.isBlank()) return "未配置 key，全落点模板降级";
        long remain = cooldownRemainingSeconds();
        if (remain > 0) {
            return "熔断中（剩余 " + (remain / 60 + 1) + " 分钟）：" + lastError.get();
        }
        if (consecutiveFailures.get() > 0) {
            return "近期失败 " + consecutiveFailures.get() + " 次：" + lastError.get();
        }
        return "正常";
    }

    private void recordFailure(String reason) {
        lastError.set(reason);
        int n = consecutiveFailures.incrementAndGet();
        if (n >= FAIL_THRESHOLD) {
            boolean billing = reason != null && (reason.contains("402") || reason.contains("30001")
                    || reason.contains("balance"));
            long span = billing ? BILLING_COOLDOWN_MS : COOLDOWN_MS;
            cooldownUntil = System.currentTimeMillis() + span;
            consecutiveFailures.set(0);
            log.warn("LLM: 连续失败达阈值，熔断 {} 分钟（原因：{}）", span / 60000, reason);
        }
    }

    private void recordSuccess() {
        consecutiveFailures.set(0);
        lastError.set("");
        cooldownUntil = 0L;
    }

    /**
     * 语义分类：GENERAL 兜底第二道。返回 11 类之一或 empty（失败/超限/不确定）。
     */
    public Optional<String> classifyTag(String title, String summary) {
        if (!available()) return Optional.empty();
        String system = "你是新闻分类器。把新闻分入且仅分入以下类别之一："
                + "TECH(科技), ECONOMY(经济), ENERGY(能源), POLITICS(政治), HEALTH(卫生), "
                + "DEFENSE(军事国防), DISASTER(灾害事故), JUSTICE(司法案件), "
                + "SPORTS(体育), ENTERTAINMENT(娱乐)。"
                + "只输出 JSON：{\"tag\":\"类别\"}。如果是普通社会新闻/软新闻无法归类，输出 {\"tag\":\"GENERAL\"}。";
        String user = title + (summary != null && !summary.isBlank() ? "\n" + summary : "");
        String resp = chat(system, user, 768);
        if (resp == null) return Optional.empty();
        String tag = extractJsonField(resp, "tag");
        if (tag == null) return Optional.empty();
        tag = tag.trim().toUpperCase();
        if ("GENERAL".equals(tag)) return Optional.empty(); // LLM 也不确定，保持 GENERAL
        if (!ALLOWED_TAGS.contains(tag)) return Optional.empty();
        return Optional.of(tag);
    }

    /**
     * 事件级摘要：多条报道提炼 2 句连贯中文，失败返回 null（调用方退回 TextRank/模板）。
     */
    public String eventSummary(String eventTitle, List<String> titles, List<String> summaries) {
        if (!available()) return null;
        StringBuilder sb = new StringBuilder("事件标题：" + eventTitle + "\n各条报道：\n");
        for (int i = 0; i < titles.size(); i++) {
            sb.append("- ").append(titles.get(i));
            if (i < summaries.size() && summaries.get(i) != null && !summaries.get(i).isBlank()) {
                String s = summaries.get(i);
                sb.append("（").append(s.length() > 150 ? s.substring(0, 150) + "…" : s).append("）");
            }
            sb.append('\n');
        }
        String system = "你是新闻编辑。根据同一国际事件的多条报道，写一段 2 句话的中文摘要："
                + "第一句说清事件本身（谁/什么/结果），第二句补充最新进展或各方反应。"
                + "只输出摘要正文，不要任何前缀、引号或解释。";
        String resp = chat(system, sb.toString(), 768);
        if (resp == null) return null;
        String text = resp.replaceAll(THINK_REGEX, "").trim();
        if (text.isEmpty()) return null;
        return text.length() > 220 ? text.substring(0, 218) + "…" : text;
    }

    /**
     * 周报叙述：基于统计与 Top 事件写 2~3 段中文综述，失败返回 null（调用方退回信号拼接）。
     */
    public String weeklyNarrative(String weekRange, Map<String, Object> stats, List<String> topEventLines) {
        if (!available()) return null;
        StringBuilder sb = new StringBuilder("统计周期：" + weekRange + "\n核心数字：");
        stats.forEach((k, v) -> sb.append(k).append('=').append(v).append(' '));
        sb.append("\n本周主要事件：\n");
        topEventLines.forEach(line -> sb.append("- ").append(line).append('\n'));
        String system = "你是国际新闻周报的主笔。根据给出的统计数字和主要事件，写一段 2~3 个自然段的中文综述："
                + "第一段总括本周国际局势的主线，第二段展开最重要的两三个事件，"
                + "如有数字亮点（危急事件数/环比变化）可以收在第三段。"
                + "用客观陈述的通讯社风格，不要 Markdown 标记，不要列表，直接输出正文。";
        String resp = chat(system, sb.toString(), 1536);
        if (resp == null) return null;
        String text = resp.replaceAll(THINK_REGEX, "").trim();
        return text.isEmpty() ? null : text;
    }

    /**
     * OpenAI 兼容 chat completions。返回原始 content（含 think 标签，由调用方剥离）；
     * 任何失败返回 null 并只记日志——LLM 永远不允许影响主流程。
     */
    private String chat(String system, String user, int maxTokens) {
        if (!available()) return null;
        try {
            Map<String, Object> body = Map.of(
                    "model", model,
                    "messages", List.of(
                            Map.of("role", "system", "content", system),
                            Map.of("role", "user", "content", user)),
                    "max_tokens", maxTokens,
                    "temperature", 0.3,
                    "stream", false);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/chat/completions"))
                    .timeout(Duration.ofMillis(timeoutMs))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
                    .build();

            callsToday.incrementAndGet();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                String errBody = response.body() == null ? "" : response.body();
                log.warn("LLM: 调用失败 status={} body={}", response.statusCode(),
                        errBody.substring(0, Math.min(200, errBody.length())));
                recordFailure("HTTP " + response.statusCode() + " " + errBody.substring(0, Math.min(80, errBody.length())));
                return null;
            }
            JsonNode content = mapper.readTree(response.body())
                    .path("choices").path(0).path("message").path("content");
            recordSuccess();
            return content.isMissingNode() ? null : content.asText();
        } catch (Exception e) {
            log.warn("LLM: 调用异常 - {}", e.getMessage());
            recordFailure(e.getClass().getSimpleName() + " " + e.getMessage());
            return null;
        }
    }

    /** 从模型输出里宽松地取 JSON 字段（容忍 think 残留/代码块包裹） */
    static String extractJsonField(String raw, String field) {
        if (raw == null) return null;
        String cleaned = raw.replaceAll(THINK_REGEX, "").trim();
        // 去掉 markdown 代码块围栏
        cleaned = cleaned.replaceAll("(?s)```(?:json)?", "").trim();
        int start = cleaned.indexOf('{');
        int end = cleaned.lastIndexOf('}');
        if (start < 0 || end <= start) return null;
        try {
            JsonNode node = new ObjectMapper().readTree(cleaned.substring(start, end + 1));
            JsonNode v = node.path(field);
            return v.isMissingNode() ? null : v.asText().trim();
        } catch (Exception e) {
            return null;
        }
    }
}
