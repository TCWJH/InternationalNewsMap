package com.mohong.newsmap.controller;

import com.mohong.newsmap.service.CaptchaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.awt.image.BufferedImage;

import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * CaptchaController 层测试（standalone MockMvc + Mockito）。
 */
@ExtendWith(MockitoExtension.class)
class CaptchaControllerTest {

    @Mock
    private CaptchaService captchaService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new CaptchaController(captchaService)).build();
    }

    @Test
    @DisplayName("GET /api/auth/captcha：返回 captchaKey 与 PNG base64")
    void generateCaptchaReturnsPngDataUrl() throws Exception {
        when(captchaService.generateCaptcha(anyString()))
                .thenReturn(new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB));

        mockMvc.perform(get("/api/auth/captcha"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.captchaKey").isString())
                .andExpect(jsonPath("$.captchaImage").value(startsWith("data:image/png;base64,")));
    }

    @Test
    @DisplayName("POST /api/auth/captcha/verify：校验通过")
    void verifyAcceptsValidCode() throws Exception {
        when(captchaService.validateCaptcha("key", "ABCD")).thenReturn(true);

        mockMvc.perform(post("/api/auth/captcha/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"captchaKey\":\"key\",\"captchaCode\":\"ABCD\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.message").value("验证码正确"));
    }

    @Test
    @DisplayName("POST /api/auth/captcha/verify：校验失败")
    void verifyRejectsInvalidCode() throws Exception {
        when(captchaService.validateCaptcha("key", "0000")).thenReturn(false);

        mockMvc.perform(post("/api/auth/captcha/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"captchaKey\":\"key\",\"captchaCode\":\"0000\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(false))
                .andExpect(jsonPath("$.message").value("验证码错误或已过期"));
    }
}
