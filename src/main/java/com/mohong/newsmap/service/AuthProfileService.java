package com.mohong.newsmap.service;

import com.mohong.newsmap.dto.UpdateProfileRequest;
import com.mohong.newsmap.dto.UserProfileDTO;
import com.mohong.newsmap.entity.AdminUser;
import com.mohong.newsmap.repository.AdminUserRepository;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 用户资料服务：资料读取、当前用户资料修改、管理员修改用户资料。
 *
 * <p>由 {@link AuthServiceImpl} 构造时装配（不注册为 Spring Bean），
 * 事务边界由 AuthServiceImpl 的对外方法控制。
 */
public class AuthProfileService {

    private final AdminUserRepository adminUserRepository;

    public AuthProfileService(AdminUserRepository adminUserRepository) {
        this.adminUserRepository = adminUserRepository;
    }

    /**
     * 按用户名获取用户资料（不含密码），用户不存在时抛出 IllegalArgumentException。
     */
    public UserProfileDTO getUserProfile(String username) {
        AdminUser user = adminUserRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("用户不存在: " + username));
        return toProfileDTO(user);
    }

    /**
     * 当前登录用户修改自己的资料（邮箱、手机号、地址、头像 URL）。
     */
    public Map<String, Object> updateProfile(String username, UpdateProfileRequest request) {
        Map<String, Object> result = new LinkedHashMap<>();

        AdminUser user = adminUserRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("用户不存在: " + username));

        if (!applyChanges(user, request, result)) {
            return result;
        }

        adminUserRepository.save(user);

        result.put("success", true);
        result.put("message", "信息修改成功");
        result.put("profile", toProfileDTO(user));
        return result;
    }

    /**
     * 管理员修改指定用户资料（邮箱、手机号、地址、头像 URL）。
     */
    public Map<String, Object> adminUpdateUser(Long userId, UpdateProfileRequest request) {
        Map<String, Object> result = new LinkedHashMap<>();

        AdminUser user = adminUserRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("用户不存在: " + userId));

        if (!applyChanges(user, request, result)) {
            return result;
        }

        adminUserRepository.save(user);

        result.put("success", true);
        result.put("message", "用户信息修改成功");
        result.put("profile", toProfileDTO(user));
        return result;
    }

    /**
     * 应用资料变更（两个入口共用，逻辑与原实现一致）。
     * 处理顺序：邮箱 → 手机号 → 地址 → 头像 URL；任一字段格式或唯一性校验失败立即返回 false，
     * 并把失败信息写入 result。
     *
     * @return true=全部校验通过；false=校验失败，result 中已带错误信息
     */
    private boolean applyChanges(AdminUser user, UpdateProfileRequest request, Map<String, Object> result) {
        // 邮箱修改
        if (request.getEmail() != null) {
            String newEmail = request.getEmail().trim();
            if (newEmail.isEmpty()) {
                user.setEmail(null);
            } else {
                if (!newEmail.matches("^[\\w.-]+@[\\w.-]+\\.[a-zA-Z]{2,}$")) {
                    result.put("success", false);
                    result.put("message", "邮箱格式不正确");
                    return false;
                }
                // 唯一性校验（排除自身）
                if (!newEmail.equals(user.getEmail()) && adminUserRepository.existsByEmail(newEmail)) {
                    result.put("success", false);
                    result.put("message", "邮箱已被占用");
                    return false;
                }
                user.setEmail(newEmail);
            }
        }

        // 手机号修改
        if (request.getPhone() != null) {
            String newPhone = request.getPhone().trim();
            if (newPhone.isEmpty()) {
                user.setPhone(null);
            } else {
                if (!newPhone.matches("^1[3-9]\\d{9}$")) {
                    result.put("success", false);
                    result.put("message", "手机号格式不正确");
                    return false;
                }
                if (!newPhone.equals(user.getPhone()) && adminUserRepository.existsByPhone(newPhone)) {
                    result.put("success", false);
                    result.put("message", "手机号已被占用");
                    return false;
                }
                user.setPhone(newPhone);
            }
        }

        // 地址修改
        if (request.getAddress() != null) {
            user.setAddress(request.getAddress().trim());
        }

        // 头像 URL 修改
        if (request.getAvatarUrl() != null) {
            String newAvatarUrl = request.getAvatarUrl().trim();
            if (newAvatarUrl.isEmpty()) {
                user.setAvatarUrl(null);
            } else {
                user.setAvatarUrl(newAvatarUrl);
            }
        }

        return true;
    }

    // ============ 转换 ============

    private UserProfileDTO toProfileDTO(AdminUser user) {
        return new UserProfileDTO(
                user.getId(),
                user.getUsername(),
                user.getRole(),
                user.getEnabled(),
                user.getEmail(),
                user.getPhone(),
                user.getAddress(),
                user.getAvatarUrl(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}
