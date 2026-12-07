package com.mohong.newsmap.service;

import com.mohong.newsmap.dto.ChangePasswordRequest;
import com.mohong.newsmap.entity.AdminUser;
import com.mohong.newsmap.repository.AdminUserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 认证凭据服务：注册校验、密码修改与密码重置。
 *
 * <p>由 {@link AuthServiceImpl} 构造时装配（不注册为 Spring Bean），
 * 因此自身不加 {@code @Transactional}：事务边界统一由 AuthServiceImpl 的对外方法控制，
 * 这里读写的是同一个持久化上下文中的托管实体。
 */
public class AuthCredentialService {

    private final AdminUserRepository adminUserRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthCredentialService(AdminUserRepository adminUserRepository,
                                 PasswordEncoder passwordEncoder) {
        this.adminUserRepository = adminUserRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * 注册新用户：用户名/密码/邮箱/手机号校验 + 唯一性校验。
     * 密码以 BCrypt 加密存储，角色固定写入 "USER"。
     */
    public Map<String, Object> register(String username, String password,
                                        String email, String phone) {
        Map<String, Object> result = new LinkedHashMap<>();

        // 用户名校验
        if (username == null || username.trim().isEmpty()) {
            result.put("success", false);
            result.put("message", "用户名不能为空");
            return result;
        }
        username = username.trim();
        if (username.length() < 3 || username.length() > 50) {
            result.put("success", false);
            result.put("message", "用户名长度应为 3-50 字符");
            return result;
        }
        if (adminUserRepository.existsByUsername(username)) {
            result.put("success", false);
            result.put("message", "用户名已被占用");
            return result;
        }

        // 密码校验
        if (password == null || password.length() < 6) {
            result.put("success", false);
            result.put("message", "密码长度不能少于 6 位");
            return result;
        }

        // 邮箱校验（可选）
        if (email != null && !email.isEmpty()) {
            email = email.trim();
            if (!email.matches("^[\\w.-]+@[\\w.-]+\\.[a-zA-Z]{2,}$")) {
                result.put("success", false);
                result.put("message", "邮箱格式不正确");
                return result;
            }
            if (adminUserRepository.existsByEmail(email)) {
                result.put("success", false);
                result.put("message", "邮箱已被占用");
                return result;
            }
        }

        // 手机号校验（可选）
        if (phone != null && !phone.isEmpty()) {
            phone = phone.trim();
            if (!phone.matches("^1[3-9]\\d{9}$")) {
                result.put("success", false);
                result.put("message", "手机号格式不正确");
                return result;
            }
            if (adminUserRepository.existsByPhone(phone)) {
                result.put("success", false);
                result.put("message", "手机号已被占用");
                return result;
            }
        }

        // 创建用户
        AdminUser user = new AdminUser();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(password));
        user.setRole("USER");
        user.setEnabled(true);
        if (email != null && !email.isEmpty()) user.setEmail(email);
        if (phone != null && !phone.isEmpty()) user.setPhone(phone);
        adminUserRepository.save(user);

        result.put("success", true);
        result.put("message", "注册成功，请登录");
        result.put("username", username);
        return result;
    }

    /**
     * 修改当前登录用户的密码：旧密码校验 + 新旧密码不相同校验。
     */
    public Map<String, Object> changePassword(String username, ChangePasswordRequest request) {
        Map<String, Object> result = new LinkedHashMap<>();

        // 1. 参数校验
        if (request.getOldPassword() == null || request.getOldPassword().isEmpty()) {
            result.put("success", false);
            result.put("message", "旧密码不能为空");
            return result;
        }
        if (request.getNewPassword() == null || request.getNewPassword().length() < 6) {
            result.put("success", false);
            result.put("message", "新密码长度不能少于 6 位");
            return result;
        }
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            result.put("success", false);
            result.put("message", "两次输入的新密码不一致");
            return result;
        }

        // 2. 旧密码校验
        AdminUser user = adminUserRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("用户不存在: " + username));
        if (!passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
            result.put("success", false);
            result.put("message", "旧密码错误");
            return result;
        }

        // 3. 新旧密码不能相同
        if (passwordEncoder.matches(request.getNewPassword(), user.getPassword())) {
            result.put("success", false);
            result.put("message", "新密码不能与旧密码相同");
            return result;
        }

        // 4. 更新密码
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        adminUserRepository.save(user);

        result.put("success", true);
        result.put("message", "密码修改成功");
        return result;
    }

    /**
     * 管理员重置指定用户密码（无需旧密码）。
     */
    public Map<String, Object> adminResetPassword(Long userId, String newPassword) {
        Map<String, Object> result = new LinkedHashMap<>();

        if (newPassword == null || newPassword.length() < 6) {
            result.put("success", false);
            result.put("message", "新密码长度不能少于 6 位");
            return result;
        }

        AdminUser user = adminUserRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("用户不存在: " + userId));

        user.setPassword(passwordEncoder.encode(newPassword));
        adminUserRepository.save(user);

        result.put("success", true);
        result.put("message", "密码重置成功");
        return result;
    }
}
