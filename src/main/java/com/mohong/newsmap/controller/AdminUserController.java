package com.mohong.newsmap.controller;

import com.mohong.newsmap.dto.UpdateProfileRequest;
import com.mohong.newsmap.dto.UserProfileDTO;
import com.mohong.newsmap.entity.AdminUser;
import com.mohong.newsmap.service.AuthServiceImpl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 管理员用户管理控制器
 * - GET    /api/admin/users          所有用户列表
 * - GET    /api/admin/users/{id}     单个用户详情
 * - PUT    /api/admin/users/{id}     管理员修改用户信息
 * - PUT    /api/admin/users/{id}/password  管理员重置用户密码
 * - GET    /api/admin/users/stats    用户统计
 */
@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {

    private final AuthServiceImpl authService;

    public AdminUserController(AuthServiceImpl authService) {
        this.authService = authService;
    }

    /**
     * GET /api/admin/users
     * 获取所有用户列表（不含密码）
     */
    @GetMapping
    public ResponseEntity<List<UserProfileDTO>> listAllUsers() {
        List<UserProfileDTO> users = authService.findAllUsers().stream()
                .map(this::toProfileDTO)
                .collect(Collectors.toList());
        return ResponseEntity.ok(users);
    }

    /**
     * GET /api/admin/users/{id}
     * 获取单个用户详情
     */
    @GetMapping("/{id}")
    public ResponseEntity<UserProfileDTO> getUser(@PathVariable Long id) {
        return authService.findById(id)
                .map(user -> ResponseEntity.ok(toProfileDTO(user)))
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * PUT /api/admin/users/{id}
     * 管理员修改用户信息（邮箱、手机、地址）
     * 请求体：{"email": "xxx", "phone": "xxx", "address": "xxx"}
     */
    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> updateUser(
            @PathVariable Long id, @RequestBody UpdateProfileRequest request) {
        Map<String, Object> result = authService.adminUpdateUser(id, request);
        boolean success = Boolean.TRUE.equals(result.get("success"));
        return success ? ResponseEntity.ok(result) : ResponseEntity.badRequest().body(result);
    }

    /**
     * PUT /api/admin/users/{id}/password
     * 管理员重置用户密码
     * 请求体：{"newPassword": "xxx"}
     */
    @PutMapping("/{id}/password")
    public ResponseEntity<Map<String, Object>> resetPassword(
            @PathVariable Long id, @RequestBody Map<String, String> payload) {
        String newPassword = payload.get("newPassword");
        Map<String, Object> result = authService.adminResetPassword(id, newPassword);
        boolean success = Boolean.TRUE.equals(result.get("success"));
        return success ? ResponseEntity.ok(result) : ResponseEntity.badRequest().body(result);
    }

    /**
     * GET /api/admin/users/stats
     * 用户统计信息
     */
    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getUserStats() {
        return ResponseEntity.ok(authService.getUserStatistics());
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
