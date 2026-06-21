package com.mohong.newsmap.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mohong.newsmap.service.AdminUserDetailsService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.RememberMeServices;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final AdminUserDetailsService userDetailsService;
    private final ObjectMapper objectMapper;
    private final RememberMeServices rememberMeServices;

    @Value("${security.remember-me.key:PRTS_REMEMBER_CHANGE_THIS_IN_PRODUCTION}")
    private String rememberMeKey;

    public SecurityConfig(AdminUserDetailsService userDetailsService,
                         ObjectMapper objectMapper,
                         RememberMeServices rememberMeServices) {
        this.userDetailsService = userDetailsService;
        this.objectMapper = objectMapper;
        this.rememberMeServices = rememberMeServices;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            // 用户详情服务
            .userDetailsService(userDetailsService)

            // 授权规则
            .authorizeHttpRequests(auth -> auth
                // 公开 API（读取）
                .requestMatchers(HttpMethod.GET, "/api/news/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/countries/**").permitAll()
                // SSE 端点（EventSource 不能带 Header）
                .requestMatchers("/api/news/stream").permitAll()
                // 认证相关
                .requestMatchers("/api/auth/**").permitAll()
                .requestMatchers("/login", "/logout").permitAll()
                // 管理页面需要认证（仅对已登录用户可见）
                .requestMatchers("/admin").authenticated()
                .requestMatchers("/profile").authenticated()
                // 静态资源
                .requestMatchers("/css/**", "/js/**", "/audio/**", "/data/**", "/lib/**", "/uploads/**", "/static/**", "/assets/**").permitAll()
                .requestMatchers("/index.html", "/", "/*.ico", "/*.png").permitAll()
                // Admin API 需要管理员角色
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                // 新闻图片上传需要管理员
                .requestMatchers("/api/upload/image/news").hasRole("ADMIN")
                // 头像上传和通用图片上传仅需要登录
                .requestMatchers("/api/upload/image/avatar").authenticated()
                .requestMatchers("/api/upload/image").authenticated()
                // 其他全部需要认证（遵循最小权限原则）
                .anyRequest().authenticated()
            )

            // 表单登录
            .formLogin(form -> form
                .loginPage("/admin")
                .loginProcessingUrl("/login")
                .defaultSuccessUrl("/admin", true)
                .failureUrl("/admin?error=true")
                .permitAll()
            )

            // Remember Me（免密登录）：使用显式 bean 保证 Controller 也能注入
            .rememberMe(remember -> remember
                .rememberMeServices(rememberMeServices)
            )

            // 退出登录
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/admin?logout=true")
                .invalidateHttpSession(true)
                .deleteCookies("JSESSIONID", "PRTS_SESSION", "remember-me")
                .permitAll()
            )

            // CSRF 配置
            .csrf(csrf -> csrf
                .ignoringRequestMatchers("/api/news/stream")
            )

            // CORS 委托给 Bean
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))

            // 异常处理
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint(authEntryPoint())
                .accessDeniedHandler(accessDeniedHandler())
            )

            // Session 管理
            .sessionManagement(session -> session
                .maximumSessions(1)
                .maxSessionsPreventsLogin(false)
            );

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of("http://localhost:8080", "http://127.0.0.1:8080",
                "http://localhost:5173", "http://127.0.0.1:5173"));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        // 限制允许的请求头，而非允许所有
        config.setAllowedHeaders(List.of("Content-Type", "X-CSRF-TOKEN", "Authorization",
                "X-Requested-With", "Accept", "Origin"));
        config.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }

    /**
     * 未认证请求的入口：AJAX 返回 401 JSON，浏览器请求重定向到登录页。
     */
    @Bean
    public AuthenticationEntryPoint authEntryPoint() {
        return (HttpServletRequest request, HttpServletResponse response, AuthenticationException ex) -> {
            if (isAjax(request)) {
                sendJsonError(response, HttpServletResponse.SC_UNAUTHORIZED,
                        "Unauthorized", "未登录或会话已过期");
            } else {
                response.sendRedirect(request.getContextPath() + "/admin?error=true");
            }
        };
    }

    /**
     * 权限不足处理器：AJAX 返回 403 JSON，浏览器请求重定向。
     */
    @Bean
    public AccessDeniedHandler accessDeniedHandler() {
        return (HttpServletRequest request, HttpServletResponse response,
                org.springframework.security.access.AccessDeniedException ex) -> {
            if (isAjax(request)) {
                sendJsonError(response, HttpServletResponse.SC_FORBIDDEN,
                        "Forbidden", "权限不足，需要管理员角色");
            } else {
                response.sendRedirect(request.getContextPath() + "/admin?forbidden=true");
            }
        };
    }

    private boolean isAjax(HttpServletRequest request) {
        String requestedWith = request.getHeader("X-Requested-With");
        String accept = request.getHeader("Accept");
        return "XMLHttpRequest".equals(requestedWith)
                || (accept != null && accept.contains("application/json"));
    }

    private void sendJsonError(HttpServletResponse response, int status,
                                String error, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        Map<String, Object> body = Map.of(
                "timestamp", LocalDateTime.now().toString(),
                "status", status,
                "error", error,
                "message", message
        );
        response.getWriter().write(objectMapper.writeValueAsString(body));
    }
}
