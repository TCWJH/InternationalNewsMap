package com.mohong.newsmap.controller;

import com.mohong.newsmap.config.OnlineUserListener;
import com.mohong.newsmap.dto.ChangePasswordRequest;
import com.mohong.newsmap.dto.UpdateProfileRequest;
import com.mohong.newsmap.dto.UserProfileDTO;
import com.mohong.newsmap.service.AdminUserDetailsService;
import com.mohong.newsmap.service.AuthServiceImpl;
import com.mohong.newsmap.service.CaptchaService;
import com.mohong.newsmap.service.RateLimitService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.RememberMeServices;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthServiceImpl authService;
    private final AdminUserDetailsService userDetailsService;
    private final RememberMeServices rememberMeServices;
    private final RateLimitService rateLimitService;
    private final CaptchaService captchaService;

    public AuthController(AuthServiceImpl authService,
                          AdminUserDetailsService userDetailsService,
                          RememberMeServices rememberMeServices,
                          RateLimitService rateLimitService,
                          CaptchaService captchaService) {
        this.authService = authService;
        this.userDetailsService = userDetailsService;
        this.rememberMeServices = rememberMeServices;
        this.rateLimitService = rateLimitService;
        this.captchaService = captchaService;
    }

    // ============ 认证状态 ============

    /**
     * GET /api/auth/status
     * 返回当前认证状态（是否已登录、用户名、角色）。
     */
    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getAuthStatus() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Map<String, Object> result = new LinkedHashMap<>();

        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            result.put("authenticated", true);
            result.put("username", auth.getName());
            auth.getAuthorities().stream()
                    .findFirst()
                    .ifPresent(a -> result.put("role", a.getAuthority().replace("ROLE_", "")));
        } else {
            result.put("authenticated", false);
        }

        return ResponseEntity.ok(result);
    }

    /**
     * GET /api/auth/csrf
     * 返回 CSRF Token 信息，供前端在写请求中注入请求头。
     */
    @GetMapping("/csrf")
    public ResponseEntity<Map<String, String>> getCsrfToken(HttpServletRequest request) {
        CsrfToken csrfToken = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        Map<String, String> result = new LinkedHashMap<>();
        if (csrfToken != null) {
            result.put("token", csrfToken.getToken());
            result.put("headerName", csrfToken.getHeaderName());
            result.put("parameterName", csrfToken.getParameterName());
        }
        return ResponseEntity.ok(result);
    }

    // ============ 登录 / 注册 ============

    /**
     * POST /api/auth/login
     * 验证码登录接口。
     * 请求体：{"username": "xxx", "password": "xxx", "captchaKey": "uuid", "captchaCode": "ABCD"}
     */
    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(@RequestBody Map<String, String> payload,
                                                     HttpServletRequest request,
                                                     HttpServletResponse response) {
        ResponseEntity<Map<String, Object>> limited = checkRateLimit("login", request);
        if (limited != null) return limited;

        String username = payload.get("username");
        String password = payload.get("password");
        String captchaKey = payload.get("captchaKey");
        String captchaCode = payload.get("captchaCode");
        boolean rememberMe = Boolean.parseBoolean(payload.getOrDefault("rememberMe", "false"));

        Map<String, Object> result = authService.login(username, password, captchaKey, captchaCode);

        boolean success = Boolean.TRUE.equals(result.get("success"));
        if (success) {
            String uname = String.valueOf(result.get("username"));
            establishAuthenticatedSession(uname, request);
            // 记住我：在响应里写入 remember-me cookie（7 天有效）
            if (rememberMe) {
                UserDetails userDetails = userDetailsService.loadUserByUsername(uname);
                Authentication auth = new UsernamePasswordAuthenticationToken(
                        userDetails, null, userDetails.getAuthorities());
                rememberMeServices.loginSuccess(request, response, auth);
            }
            result = new LinkedHashMap<>(result);
            result.put("authenticated", true);
        }
        return success ? ResponseEntity.ok(result) : ResponseEntity.badRequest().body(result);
    }

    /**
     * POST /api/auth/register
     * 公开注册新用户（默认角色 USER）。
     * 需图形验证码 + IP 限流，防止脚本批量注册。
     * 请求体：{"username": "xxx", "password": "xxx", "captchaKey": "xxx", "captchaCode": "ABCD", "email": "xxx", "phone": "xxx"}
     */
    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(@RequestBody Map<String, String> payload,
                                                        HttpServletRequest request) {
        ResponseEntity<Map<String, Object>> limited = checkRateLimit("register", request);
        if (limited != null) return limited;

        String username = payload.get("username");
        String password = payload.get("password");
        String email = payload.getOrDefault("email", "");
        String phone = payload.getOrDefault("phone", "");

        // 图形验证码校验（一次性，失败即消费，前端会自动刷新）
        if (!captchaService.validateCaptcha(payload.get("captchaKey"), payload.get("captchaCode"))) {
            Map<String, Object> captchaError = new LinkedHashMap<>();
            captchaError.put("success", false);
            captchaError.put("message", "验证码错误或已过期");
            return ResponseEntity.badRequest().body(captchaError);
        }

        Map<String, Object> result = authService.register(username, password, email, phone);

        boolean success = Boolean.TRUE.equals(result.get("success"));
        return success ? ResponseEntity.ok(result) : ResponseEntity.badRequest().body(result);
    }

    // ============ 验证码免密登录 ============

    /**
     * POST /api/auth/send-verify-code
     * 发送验证码到邮箱或手机。
     * 请求体：{"type": "email|phone", "identifier": "xxx"}
     */
    @PostMapping("/send-verify-code")
    public ResponseEntity<Map<String, Object>> sendVerifyCode(@RequestBody Map<String, String> payload,
                                                              HttpServletRequest request) {
        ResponseEntity<Map<String, Object>> limited = checkRateLimit("send-verify-code", request);
        if (limited != null) return limited;

        String type = payload.getOrDefault("type", "email");
        String identifier = payload.get("identifier");

        Map<String, Object> result = authService.sendVerifyCode(type, identifier);

        boolean success = Boolean.TRUE.equals(result.get("success"));
        return success ? ResponseEntity.ok(result) : ResponseEntity.badRequest().body(result);
    }

    /**
     * POST /api/auth/login-without-password
     * 验证码免密登录。
     * 请求体：{"type": "email|phone", "identifier": "xxx", "verifyCode": "123456"}
     */
    @PostMapping("/login-without-password")
    public ResponseEntity<Map<String, Object>> loginWithoutPassword(@RequestBody Map<String, String> payload, HttpServletRequest request) {
        String type = payload.getOrDefault("type", "email");
        String identifier = payload.get("identifier");
        String verifyCode = payload.get("verifyCode");

        Map<String, Object> result = authService.loginWithoutPassword(type, identifier, verifyCode);

        boolean success = Boolean.TRUE.equals(result.get("success"));
        if (success) {
            establishAuthenticatedSession(String.valueOf(result.get("username")), request);
            result = new LinkedHashMap<>(result);
            result.put("authenticated", true);
        }
        return success ? ResponseEntity.ok(result) : ResponseEntity.badRequest().body(result);
    }

    // ============ 用户信息 ============

    /**
     * GET /api/auth/profile
     * 获取当前登录用户信息（不含密码）。
     */
    @GetMapping("/profile")
    public ResponseEntity<UserProfileDTO> getProfile() {
        String username = getCurrentUsername();
        if (username == null) {
            return ResponseEntity.status(401).build();
        }
        UserProfileDTO profile = authService.getUserProfile(username);
        return ResponseEntity.ok(profile);
    }

    /**
     * PUT /api/auth/profile
     * 修改当前用户信息（邮箱、手机、地址）。
     * 请求体：{"email": "xxx", "phone": "xxx", "address": "xxx"}
     */
    @PutMapping("/profile")
    public ResponseEntity<Map<String, Object>> updateProfile(@RequestBody UpdateProfileRequest request) {
        String username = getCurrentUsername();
        if (username == null) {
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("success", false);
            error.put("message", "未登录");
            return ResponseEntity.status(401).body(error);
        }

        Map<String, Object> result = authService.updateProfile(username, request);
        boolean success = Boolean.TRUE.equals(result.get("success"));
        return success ? ResponseEntity.ok(result) : ResponseEntity.badRequest().body(result);
    }

    /**
     * PUT /api/auth/password
     * 修改当前用户密码。
     * 请求体：{"oldPassword": "xxx", "newPassword": "xxx", "confirmPassword": "xxx"}
     */
    @PutMapping("/password")
    public ResponseEntity<Map<String, Object>> changePassword(@RequestBody ChangePasswordRequest request) {
        String username = getCurrentUsername();
        if (username == null) {
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("success", false);
            error.put("message", "未登录");
            return ResponseEntity.status(401).body(error);
        }

        Map<String, Object> result = authService.changePassword(username, request);
        boolean success = Boolean.TRUE.equals(result.get("success"));
        return success ? ResponseEntity.ok(result) : ResponseEntity.badRequest().body(result);
    }

    // ============ 在线用户 ============

    /**
     * GET /api/auth/online
     * 返回当前在线用户数量和会话信息。
     */
    @GetMapping("/online")
    public ResponseEntity<Map<String, Object>> getOnlineUsers() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("onlineCount", OnlineUserListener.getOnlineCount());
        result.put("onlineSessions", OnlineUserListener.getOnlineSessions().size());
        return ResponseEntity.ok(result);
    }

    // ============ 唯一性检查 ============

    /**
     * GET /api/auth/check-username?username=xxx
     * 带 IP 限流，防止批量探测已注册用户名（用户枚举）。
     */
    @GetMapping("/check-username")
    public ResponseEntity<Map<String, Object>> checkUsername(@RequestParam String username,
                                                             HttpServletRequest request) {
        ResponseEntity<Map<String, Object>> limited = checkRateLimit("check-username", request);
        if (limited != null) return limited;

        Map<String, Object> result = new LinkedHashMap<>();
        if (username == null || username.trim().isEmpty()) {
            result.put("available", false);
            result.put("message", "用户名不能为空");
        } else if (username.trim().length() < 3) {
            result.put("available", false);
            result.put("message", "用户名至少 3 个字符");
        } else {
            boolean exists = authService.existsByUsername(username.trim());
            result.put("available", !exists);
            result.put("message", exists ? "该用户名已被占用" : "可用");
        }
        return ResponseEntity.ok(result);
    }

    /**
     * GET /api/auth/check-email?email=xxx
     */
    @GetMapping("/check-email")
    public ResponseEntity<Map<String, Object>> checkEmail(@RequestParam String email,
                                                          HttpServletRequest request) {
        ResponseEntity<Map<String, Object>> limited = checkRateLimit("check-email", request);
        if (limited != null) return limited;

        Map<String, Object> result = new LinkedHashMap<>();
        if (email == null || email.trim().isEmpty()) {
            result.put("available", true);
            result.put("message", "可选");
        } else {
            if (!email.trim().matches("^[\\w.-]+@[\\w.-]+\\.[a-zA-Z]{2,}$")) {
                result.put("available", false);
                result.put("message", "邮箱格式不正确");
            } else {
                boolean exists = authService.existsByEmail(email.trim());
                result.put("available", !exists);
                result.put("message", exists ? "该邮箱已被占用" : "可用");
            }
        }
        return ResponseEntity.ok(result);
    }

    /**
     * GET /api/auth/check-phone?phone=xxx
     */
    @GetMapping("/check-phone")
    public ResponseEntity<Map<String, Object>> checkPhone(@RequestParam String phone,
                                                          HttpServletRequest request) {
        ResponseEntity<Map<String, Object>> limited = checkRateLimit("check-phone", request);
        if (limited != null) return limited;

        Map<String, Object> result = new LinkedHashMap<>();
        if (phone == null || phone.trim().isEmpty()) {
            result.put("available", true);
            result.put("message", "可选");
        } else {
            if (!phone.trim().matches("^1[3-9]\\d{9}$")) {
                result.put("available", false);
                result.put("message", "手机号格式不正确");
            } else {
                boolean exists = authService.existsByPhone(phone.trim());
                result.put("available", !exists);
                result.put("message", exists ? "该手机号已被占用" : "可用");
            }
        }
        return ResponseEntity.ok(result);
    }

    // ============ 工具方法 ============

    /**
     * IP 限流检查，超过限制返回 429。
     * @return null=放行；否则返回 429 响应
     */
    private ResponseEntity<Map<String, Object>> checkRateLimit(String action, HttpServletRequest request) {
        if (rateLimitService.tryAcquire(action, clientIp(request))) {
            return null;
        }
        Map<String, Object> error = new LinkedHashMap<>();
        error.put("success", false);
        error.put("message", "请求过于频繁，请稍后再试");
        return ResponseEntity.status(429).body(error);
    }

    /** 提取客户端真实 IP（兼容反向代理 X-Forwarded-For） */
    private String clientIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    /**
     * POST /api/auth/logout
     * 登出：销毁会话、清除安全上下文、删除 remember-me cookie。
     * 会话销毁事件会经 HttpSessionEventPublisher 通知 SessionRegistry 与在线用户监听器。
     */
    @PostMapping("/logout")
    public ResponseEntity<Map<String, Object>> logout(HttpServletRequest request,
                                                      HttpServletResponse response) {
        // 清除 remember-me cookie（7 天免登令牌）
        Cookie rememberMeCookie = new Cookie("remember-me", null);
        rememberMeCookie.setPath("/");
        rememberMeCookie.setHttpOnly(true);
        rememberMeCookie.setMaxAge(0);
        response.addCookie(rememberMeCookie);

        // 销毁会话并清除安全上下文
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("message", "已退出登录");
        return ResponseEntity.ok(result);
    }

    private void establishAuthenticatedSession(String username, HttpServletRequest request) {
        // 会话固定攻击防护：登录成功前销毁旧会话，强制分配全新会话 ID
        HttpSession oldSession = request.getSession(false);
        if (oldSession != null) {
            oldSession.invalidate();
        }

        UserDetails userDetails = userDetailsService.loadUserByUsername(username);
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                userDetails,
                null,
                userDetails.getAuthorities()
        );
        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        HttpSession session = request.getSession(true);
        session.setAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                context
        );
    }

    private String getCurrentUsername() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            return auth.getName();
        }
        return null;
    }
}
