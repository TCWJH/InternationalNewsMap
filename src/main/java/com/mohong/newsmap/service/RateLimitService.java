package com.mohong.newsmap.service;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 简单的内存固定窗口限流器，按「动作 + 客户端 IP」维度限制请求频率。
 * 用于缓解用户枚举、批量注册、验证码轰炸、登录爆破等滥用行为。
 *
 * 单机内存实现（与 CaptchaService/VerifyCodeService 一致的取舍），
 * 多实例部署时需替换为 Redis 等集中式限流方案。
 */
@Service
public class RateLimitService {

    private static final Logger log = LoggerFactory.getLogger(RateLimitService.class);

    /** 限流规则: 动作名 -> [窗口时长ms, 窗口内最大次数] */
    private static final Map<String, long[]> RULES = Map.of(
            "login",            new long[]{60_000, 10},   // 登录: 每分钟 10 次
            "register",         new long[]{60_000, 5},    // 注册: 每分钟 5 次
            "check-username",   new long[]{60_000, 30},   // 实时校验（前端输入触发）: 每分钟 30 次
            "check-email",      new long[]{60_000, 30},
            "check-phone",      new long[]{60_000, 30},
            "send-verify-code", new long[]{60_000, 3}     // 验证码发送: 每分钟 3 次，防轰炸
    );

    /** 计数槽: "动作:IP" -> [窗口起始时间戳, 窗口内已计数] */
    private final ConcurrentHashMap<String, long[]> counters = new ConcurrentHashMap<>();

    /** 定时清理过期窗口，防止 map 无限膨胀 */
    private final ScheduledExecutorService cleaner = Executors.newSingleThreadScheduledExecutor();

    public RateLimitService() {
        cleaner.scheduleAtFixedRate(this::cleanExpired, 5, 5, TimeUnit.MINUTES);
    }

    @PreDestroy
    public void shutdown() {
        cleaner.shutdown();
    }

    /**
     * 尝试获取一次请求配额。
     * @param action   动作名（须在 RULES 中注册，未注册的动作不限制）
     * @param clientIp 客户端 IP
     * @return true=放行, false=超过频率限制
     */
    public boolean tryAcquire(String action, String clientIp) {
        long[] rule = RULES.get(action);
        if (rule == null || clientIp == null || clientIp.isBlank()) {
            return true;
        }
        long windowMs = rule[0];
        long maxPerWindow = rule[1];
        long now = System.currentTimeMillis();
        String key = action + ":" + clientIp;

        long[] slot = counters.compute(key, (k, v) -> {
            if (v == null || now - v[0] >= windowMs) {
                return new long[]{now, 1};
            }
            v[1]++;
            return v;
        });

        boolean allowed = slot[1] <= maxPerWindow;
        if (!allowed) {
            log.warn("RATE LIMIT: {} 被 {} (IP={}) 限流", action, slot[1], clientIp);
        }
        return allowed;
    }

    private void cleanExpired() {
        long now = System.currentTimeMillis();
        counters.entrySet().removeIf(e -> {
            long[] rule = RULES.get(e.getKey().split(":", 2)[0]);
            return rule != null && now - e.getValue()[0] >= rule[0] * 10;
        });
    }
}
