package com.mohong.newsmap.controller;

import com.mohong.newsmap.dto.UserProfileDTO;
import com.mohong.newsmap.service.AdminUserDetailsService;
import com.mohong.newsmap.service.AuthServiceImpl;
import com.mohong.newsmap.service.CaptchaService;
import com.mohong.newsmap.service.RateLimitService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.RememberMeServices;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * AuthController 层测试：standalone MockMvc + Mockito，不启动 Spring 上下文、不连库。
 */
@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock
    private AuthServiceImpl authService;

    @Mock
    private AdminUserDetailsService userDetailsService;

    @Mock
    private RememberMeServices rememberMeServices;

    @Mock
    private RateLimitService rateLimitService;

    @Mock
    private CaptchaService captchaService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        AuthController controller = new AuthController(authService, userDetailsService,
                rememberMeServices, rateLimitService, captchaService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    // ============ /status ============

    @Test
    @DisplayName("GET /status：匿名请求只返回 authenticated=false")
    void statusReportsAnonymous() throws Exception {
        mockMvc.perform(get("/api/auth/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(false))
                .andExpect(jsonPath("$.username").doesNotExist());
    }

    @Test
    @DisplayName("GET /status：已登录返回用户名与去掉 ROLE_ 前缀的角色")
    void statusReportsAuthenticatedUser() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(authentication("alice", "ADMIN"));

        mockMvc.perform(get("/api/auth/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(true))
                .andExpect(jsonPath("$.username").value("alice"))
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }

    @Test
    @DisplayName("GET /csrf：没有 CSRF token 时返回空对象")
    void csrfWithoutTokenReturnsEmptyMap() throws Exception {
        mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    // ============ /login ============

    @Test
    @DisplayName("POST /login：限流命中返回 429 且不调用业务层")
    void loginIsRateLimited() throws Exception {
        when(rateLimitService.tryAcquire(eq("login"), anyString())).thenReturn(false);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"alice\",\"password\":\"secret\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("请求过于频繁，请稍后再试"));

        verifyNoInteractions(authService);
    }

    @Test
    @DisplayName("POST /login：成功时返回 authenticated=true 并写入安全上下文")
    void loginSucceedsAndEstablishesSession() throws Exception {
        when(rateLimitService.tryAcquire(eq("login"), anyString())).thenReturn(true);
        when(authService.login("alice", "secret", "key", "code"))
                .thenReturn(mapOf("success", true, "message", "登录成功",
                        "username", "alice", "role", "USER"));
        UserDetails userDetails = new User("alice", "pwd", true, true, true, true,
                List.of(new SimpleGrantedAuthority("ROLE_USER")));
        when(userDetailsService.loadUserByUsername("alice")).thenReturn(userDetails);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"alice\",\"password\":\"secret\","
                                + "\"captchaKey\":\"key\",\"captchaCode\":\"code\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.authenticated").value(true));

        Authentication current = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(current);
        assertEquals("alice", current.getName());
    }

    @Test
    @DisplayName("POST /login：业务失败返回 400 与错误信息")
    void loginFailureReturnsBadRequest() throws Exception {
        when(rateLimitService.tryAcquire(eq("login"), anyString())).thenReturn(true);
        when(authService.login("bob", "bad", null, null))
                .thenReturn(mapOf("success", false, "message", "用户名或密码错误"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"bob\",\"password\":\"bad\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("用户名或密码错误"));
    }

    // ============ /register ============

    @Test
    @DisplayName("POST /register：图形验证码错误返回 400 且不调用注册")
    void registerRejectsBadCaptcha() throws Exception {
        when(rateLimitService.tryAcquire(eq("register"), anyString())).thenReturn(true);
        when(captchaService.validateCaptcha("key", "bad")).thenReturn(false);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"new\",\"password\":\"secret\","
                                + "\"captchaKey\":\"key\",\"captchaCode\":\"bad\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("验证码错误或已过期"));

        verifyNoInteractions(authService);
    }

    @Test
    @DisplayName("POST /register：验证码通过后进入注册流程")
    void registerDelegatesToService() throws Exception {
        when(rateLimitService.tryAcquire(eq("register"), anyString())).thenReturn(true);
        when(captchaService.validateCaptcha("key", "ok")).thenReturn(true);
        when(authService.register("new", "secret", "", ""))
                .thenReturn(mapOf("success", true, "message", "注册成功，请登录", "username", "new"));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"new\",\"password\":\"secret\","
                                + "\"captchaKey\":\"key\",\"captchaCode\":\"ok\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    // ============ 唯一性检查 ============

    @Test
    @DisplayName("GET /check-username：已存在返回 available=false")
    void checkUsernameReportsTaken() throws Exception {
        when(rateLimitService.tryAcquire(eq("check-username"), anyString())).thenReturn(true);
        when(authService.existsByUsername("taken")).thenReturn(true);

        mockMvc.perform(get("/api/auth/check-username").param("username", "taken"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.message").value("该用户名已被占用"));
    }

    @Test
    @DisplayName("GET /check-username：过短用户名不查库")
    void checkUsernameRejectsTooShort() throws Exception {
        when(rateLimitService.tryAcquire(eq("check-username"), anyString())).thenReturn(true);

        mockMvc.perform(get("/api/auth/check-username").param("username", "ab"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.message").value("用户名至少 3 个字符"));

        verify(authService, org.mockito.Mockito.never()).existsByUsername(anyString());
    }

    @Test
    @DisplayName("GET /check-email：空值返回可选")
    void checkEmailBlankIsOptional() throws Exception {
        when(rateLimitService.tryAcquire(eq("check-email"), anyString())).thenReturn(true);

        mockMvc.perform(get("/api/auth/check-email").param("email", ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.message").value("可选"));
    }

    @Test
    @DisplayName("GET /check-phone：格式非法被拒绝")
    void checkPhoneRejectsInvalidFormat() throws Exception {
        when(rateLimitService.tryAcquire(eq("check-phone"), anyString())).thenReturn(true);

        mockMvc.perform(get("/api/auth/check-phone").param("phone", "12345"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.message").value("手机号格式不正确"));
    }

    // ============ /profile ============

    @Test
    @DisplayName("GET /profile：未登录返回 401")
    void profileRequiresLogin() throws Exception {
        mockMvc.perform(get("/api/auth/profile"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(authService);
    }

    @Test
    @DisplayName("GET /profile：已登录返回资料")
    void profileReturnsCurrentUser() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(authentication("alice", "USER"));
        UserProfileDTO profile = new UserProfileDTO();
        profile.setId(1L);
        profile.setUsername("alice");
        profile.setEmail("alice@example.com");
        when(authService.getUserProfile("alice")).thenReturn(profile);

        mockMvc.perform(get("/api/auth/profile"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("alice"))
                .andExpect(jsonPath("$.email").value("alice@example.com"));
    }

    @Test
    @DisplayName("PUT /password：未登录返回 401 与未登录提示")
    void changePasswordRequiresLogin() throws Exception {
        mockMvc.perform(put("/api/auth/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"oldPassword\":\"old1\",\"newPassword\":\"new1\",\"confirmPassword\":\"new1\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("未登录"));

        verifyNoInteractions(authService);
    }

    @Test
    @DisplayName("PUT /password：已登录时透传业务层结果")
    void changePasswordDelegatesToService() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(authentication("alice", "USER"));
        when(authService.changePassword(eq("alice"), org.mockito.ArgumentMatchers.any()))
                .thenReturn(mapOf("success", true, "message", "密码修改成功"));

        mockMvc.perform(put("/api/auth/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"oldPassword\":\"old1\",\"newPassword\":\"new1\",\"confirmPassword\":\"new1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    // ============ /logout ============

    @Test
    @DisplayName("POST /logout：清理会话并返回成功")
    void logoutClearsSession() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(authentication("alice", "USER"));

        mockMvc.perform(post("/api/auth/logout"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("已退出登录"));
    }

    // ============ /profile（更新） ============

    @Test
    @DisplayName("PUT /profile：未登录返回 401 与未登录提示")
    void updateProfileRequiresLogin() throws Exception {
        mockMvc.perform(put("/api/auth/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"new@example.com\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("未登录"));

        verifyNoInteractions(authService);
    }

    @Test
    @DisplayName("PUT /profile：已登录时透传业务层结果")
    void updateProfileDelegatesToService() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(authentication("alice", "USER"));
        when(authService.updateProfile(eq("alice"), org.mockito.ArgumentMatchers.any()))
                .thenReturn(mapOf("success", true, "message", "信息修改成功"));

        mockMvc.perform(put("/api/auth/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"new@example.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("信息修改成功"));
    }

    // ============ 验证码登录 / 发送验证码 ============

    @Test
    @DisplayName("POST /send-verify-code：透传验证码发送结果（含 debugCode）")
    void sendVerifyCodeDelegatesToService() throws Exception {
        when(rateLimitService.tryAcquire(eq("send-verify-code"), anyString())).thenReturn(true);
        when(authService.sendVerifyCode("email", "alice@example.com"))
                .thenReturn(mapOf("success", true, "message", "验证码已生成（开发模式）",
                        "debugCode", "123456", "expireMinutes", 10));

        mockMvc.perform(post("/api/auth/send-verify-code")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"email\",\"identifier\":\"alice@example.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.debugCode").value("123456"));
    }

    @Test
    @DisplayName("POST /login-without-password：验证码登录成功写入安全上下文")
    void loginWithoutPasswordEstablishesSession() throws Exception {
        when(authService.loginWithoutPassword("email", "alice@example.com", "123456"))
                .thenReturn(mapOf("success", true, "message", "登录成功",
                        "username", "alice", "role", "USER"));
        UserDetails userDetails = new User("alice", "pwd", true, true, true, true,
                List.of(new SimpleGrantedAuthority("ROLE_USER")));
        when(userDetailsService.loadUserByUsername("alice")).thenReturn(userDetails);

        mockMvc.perform(post("/api/auth/login-without-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"email\",\"identifier\":\"alice@example.com\","
                                + "\"verifyCode\":\"123456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.authenticated").value(true));

        Authentication current = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(current);
        assertEquals("alice", current.getName());
    }

    // ============ /check-email（已占用） ============

    @Test
    @DisplayName("GET /check-email：已注册邮箱返回 available=false")
    void checkEmailReportsTaken() throws Exception {
        when(rateLimitService.tryAcquire(eq("check-email"), anyString())).thenReturn(true);
        when(authService.existsByEmail("taken@example.com")).thenReturn(true);

        mockMvc.perform(get("/api/auth/check-email").param("email", "taken@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.message").value("该邮箱已被占用"));
    }

    // ============ helpers ============

    private static Authentication authentication(String username, String role) {
        UserDetails user = new User(username, "pwd", true, true, true, true,
                List.of(new SimpleGrantedAuthority("ROLE_" + role)));
        return new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
    }

    private static Map<String, Object> mapOf(Object... keyValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            map.put(String.valueOf(keyValues[i]), keyValues[i + 1]);
        }
        return map;
    }
}
