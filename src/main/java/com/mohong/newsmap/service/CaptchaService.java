package com.mohong.newsmap.service;

import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Service;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.security.SecureRandom;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 图片验证码服务
 * - 生成图形验证码（含干扰线/噪点）
 * - 缓存验证码到内存（5 分钟过期）
 * - 校验验证码（一次性使用，验证后立即删除）
 */
@Service
public class CaptchaService {

    /** 验证码长度 */
    private static final int CODE_LENGTH = 4;
    /** 图片宽度 */
    private static final int WIDTH = 120;
    /** 图片高度 */
    private static final int HEIGHT = 40;
    /** 验证码过期时间（分钟） */
    private static final int EXPIRE_MINUTES = 5;

    /** 验证码字符池（去除易混淆字符 0/O/1/I/l） */
    private static final String CHAR_POOL = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    /** 验证码缓存: key -> { code, expireTime } */
    private final ConcurrentHashMap<String, CaptchaEntry> captchaCache = new ConcurrentHashMap<>();

    private final SecureRandom random = new SecureRandom();

    /** 定时清理过期验证码 */
    private final ScheduledExecutorService cleaner = Executors.newSingleThreadScheduledExecutor();

    public CaptchaService() {
        // 每分钟清理一次过期验证码
        cleaner.scheduleAtFixedRate(this::cleanExpired, 1, 1, TimeUnit.MINUTES);
    }

    @PreDestroy
    public void shutdown() {
        cleaner.shutdown();
    }

    /**
     * 生成验证码图片
     * @param captchaKey 客户端提供的唯一 key（用于后续校验）
     * @return 包含验证码的图片
     */
    public BufferedImage generateCaptcha(String captchaKey) {
        String code = generateRandomCode();
        long expireTime = System.currentTimeMillis() + EXPIRE_MINUTES * 60 * 1000L;
        captchaCache.put(captchaKey, new CaptchaEntry(code, expireTime));

        return drawCaptchaImage(code);
    }

    /**
     * 校验验证码（一次性，校验后立即删除）
     * @param captchaKey 缓存 key
     * @param inputCode 用户输入的验证码
     * @return 是否匹配
     */
    public boolean validateCaptcha(String captchaKey, String inputCode) {
        if (captchaKey == null || inputCode == null) {
            return false;
        }

        CaptchaEntry entry = captchaCache.remove(captchaKey);
        if (entry == null) {
            return false; // 不存在或已使用
        }

        if (System.currentTimeMillis() > entry.expireTime) {
            return false; // 已过期
        }

        return entry.code.equalsIgnoreCase(inputCode.trim());
    }

    // ============ 私有方法 ============

    private String generateRandomCode() {
        StringBuilder sb = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            sb.append(CHAR_POOL.charAt(random.nextInt(CHAR_POOL.length())));
        }
        return sb.toString();
    }

    private BufferedImage drawCaptchaImage(String code) {
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();

        // 背景
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, WIDTH, HEIGHT);

        // 边框
        g.setColor(Color.LIGHT_GRAY);
        g.drawRect(0, 0, WIDTH - 1, HEIGHT - 1);

        // 干扰线（8 条）
        for (int i = 0; i < 8; i++) {
            g.setColor(randomColor(150, 200));
            g.drawLine(random.nextInt(WIDTH), random.nextInt(HEIGHT),
                       random.nextInt(WIDTH), random.nextInt(HEIGHT));
        }

        // 噪点（50 个）
        for (int i = 0; i < 50; i++) {
            g.setColor(randomColor(100, 255));
            g.fillOval(random.nextInt(WIDTH), random.nextInt(HEIGHT), 2, 2);
        }

        // 绘制验证码字符
        g.setFont(new Font("Arial", Font.BOLD | Font.ITALIC, 28));
        for (int i = 0; i < code.length(); i++) {
            g.setColor(randomColor(20, 130));
            // 随机旋转
            double theta = (random.nextDouble() - 0.5) * 0.4;
            int x = 20 + i * 25;
            int y = 28 + random.nextInt(6) - 3;
            g.rotate(theta, x, y);
            g.drawString(String.valueOf(code.charAt(i)), x, y);
            g.rotate(-theta, x, y);
        }

        g.dispose();
        return image;
    }

    private Color randomColor(int min, int max) {
        int r = min + random.nextInt(max - min);
        int g = min + random.nextInt(max - min);
        int b = min + random.nextInt(max - min);
        return new Color(r, g, b);
    }

    private void cleanExpired() {
        long now = System.currentTimeMillis();
        captchaCache.entrySet().removeIf(e -> now > e.getValue().expireTime);
    }

    // ============ 内部类 ============

    private static class CaptchaEntry {
        final String code;
        final long expireTime;

        CaptchaEntry(String code, long expireTime) {
            this.code = code;
            this.expireTime = expireTime;
        }
    }
}
