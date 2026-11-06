package com.mohong.newsmap.service;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 验证码登录服务
 * - 生成 6 位数字验证码
 * - 缓存到内存（10 分钟过期）
 * - 校验验证码（一次性使用）
 */
@Service
public class VerifyCodeService {

    private static final Logger log = LoggerFactory.getLogger(VerifyCodeService.class);

    /** 验证码长度（6 位数字） */
    private static final int CODE_LENGTH = 6;
    /** 验证码过期时间（分钟） */
    private static final int EXPIRE_MINUTES = 10;
    /** 每个标识符的最大尝试次数 */
    private static final int MAX_ATTEMPTS = 5;

    /** 验证码缓存: identifier -> { code, expireTime, attempts } */
    private final ConcurrentHashMap<String, VerifyCodeEntry> verifyCodeCache = new ConcurrentHashMap<>();

    private final SecureRandom random = new SecureRandom();

    /** 定时清理过期验证码 */
    private final ScheduledExecutorService cleaner = Executors.newSingleThreadScheduledExecutor();

    public VerifyCodeService() {
        cleaner.scheduleAtFixedRate(this::cleanExpired, 1, 1, TimeUnit.MINUTES);
    }

    @PreDestroy
    public void shutdown() {
        cleaner.shutdown();
    }

    /**
     * 生成验证码（不发送，仅返回 code）
     *
     * 当前项目未接入真实邮件/短信通道，验证码会打印到应用日志，
     * 由 AuthServiceImpl 根据开发模式开关决定是否回传给前端。
     * 接入真实通道后，应在此处（或调用方）触发 sendMail/sendSms 并移除日志打印。
     *
     * @param identifier 邮箱或手机号
     * @return 6 位数字验证码
     */
    public String generateCode(String identifier) {
        String code = generateRandomCode();
        long expireTime = System.currentTimeMillis() + EXPIRE_MINUTES * 60 * 1000L;
        // 覆盖旧的验证码
        verifyCodeCache.put(normalize(identifier), new VerifyCodeEntry(code, expireTime, 0));
        // debug 级别且默认日志配置不输出 debug，避免生产环境把验证码写进日志
        log.debug("[开发模式] 免密登录验证码已生成: identifier={}, code={}",
                identifier, code);
        return code;
    }

    /**
     * 校验验证码（一次性，校验后删除）
     * @param identifier 邮箱或手机号
     * @param inputCode 用户输入的验证码
     * @return 是否匹配
     */
    public boolean validateCode(String identifier, String inputCode) {
        String key = normalize(identifier);
        if (key == null || inputCode == null) {
            return false;
        }

        VerifyCodeEntry entry = verifyCodeCache.get(key);
        if (entry == null) {
            return false;
        }

        // 检查过期
        if (System.currentTimeMillis() > entry.expireTime) {
            verifyCodeCache.remove(key);
            return false;
        }

        // 检查尝试次数
        if (entry.attempts.incrementAndGet() > MAX_ATTEMPTS) {
            verifyCodeCache.remove(key);
            return false;
        }

        boolean match = entry.code.equals(inputCode.trim());
        if (match) {
            verifyCodeCache.remove(key); // 一次性使用
        }
        return match;
    }

    private String generateRandomCode() {
        StringBuilder sb = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            sb.append(random.nextInt(10));
        }
        return sb.toString();
    }

    private String normalize(String identifier) {
        if (identifier == null) return null;
        return identifier.trim().toLowerCase();
    }

    private void cleanExpired() {
        long now = System.currentTimeMillis();
        verifyCodeCache.entrySet().removeIf(e -> now > e.getValue().expireTime);
    }

    private static class VerifyCodeEntry {
        final String code;
        final long expireTime;
        final AtomicInteger attempts;

        VerifyCodeEntry(String code, long expireTime, int attempts) {
            this.code = code;
            this.expireTime = expireTime;
            this.attempts = new AtomicInteger(attempts);
        }
    }
}
