package com.mohong.newsmap.controller;

import com.mohong.newsmap.service.CaptchaService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.imageio.ImageIO;
import java.io.ByteArrayOutputStream;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 验证码控制器
 * - GET /api/auth/captcha  生成验证码图片（返回 Base64 + key）
 * - POST /api/auth/captcha/verify  校验验证码（调试用）
 */
@RestController
@RequestMapping("/api/auth/captcha")
public class CaptchaController {

    private final CaptchaService captchaService;

    public CaptchaController(CaptchaService captchaService) {
        this.captchaService = captchaService;
    }

    /**
     * 生成图片验证码
     * 返回 JSON: { "captchaKey": "uuid", "captchaImage": "data:image/png;base64,..." }
     */
    @GetMapping
    public ResponseEntity<Map<String, String>> generateCaptcha() {
        String captchaKey = UUID.randomUUID().toString().replace("-", "");
        java.awt.image.BufferedImage image = captchaService.generateCaptcha(captchaKey);

        // 转为 Base64
        String base64Image;
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", baos);
            base64Image = "data:image/png;base64," + Base64.getEncoder().encodeToString(baos.toByteArray());
        } catch (Exception e) {
            Map<String, String> error = new LinkedHashMap<>();
            error.put("error", "验证码生成失败: " + e.getMessage());
            return ResponseEntity.internalServerError().body(error);
        }

        Map<String, String> result = new LinkedHashMap<>();
        result.put("captchaKey", captchaKey);
        result.put("captchaImage", base64Image);
        return ResponseEntity.ok(result);
    }

    /**
     * 校验验证码（调试/测试用）
     * POST body: { "captchaKey": "xxx", "captchaCode": "ABCD" }
     */
    @PostMapping("/verify")
    public ResponseEntity<Map<String, Object>> verifyCaptcha(@RequestBody Map<String, String> payload) {
        String captchaKey = payload.get("captchaKey");
        String captchaCode = payload.get("captchaCode");

        boolean valid = captchaService.validateCaptcha(captchaKey, captchaCode);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("valid", valid);
        result.put("message", valid ? "验证码正确" : "验证码错误或已过期");
        return ResponseEntity.ok(result);
    }
}
