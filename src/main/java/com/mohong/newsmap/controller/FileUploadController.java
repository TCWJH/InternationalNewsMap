package com.mohong.newsmap.controller;

import com.mohong.newsmap.dto.UploadResultDTO;
import com.mohong.newsmap.entity.AdminUser;
import com.mohong.newsmap.repository.AdminUserRepository;
import com.mohong.newsmap.service.FileStorageService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * 文件上传控制器
 * - POST /api/upload/image          上传图片（需要登录）
 * - POST /api/upload/image/news     上传新闻图片（需要 ADMIN）
 * - POST /api/upload/image/avatar   上传头像（需要登录）
 */
@RestController
@RequestMapping("/api/upload")
public class FileUploadController {

    private final FileStorageService fileStorageService;
    private final AdminUserRepository adminUserRepository;

    public FileUploadController(FileStorageService fileStorageService, AdminUserRepository adminUserRepository) {
        this.fileStorageService = fileStorageService;
        this.adminUserRepository = adminUserRepository;
    }

    /**
     * POST /api/upload/image
     * 通用图片上传接口（需要登录）
     */
    @PostMapping("/image")
    public ResponseEntity<UploadResultDTO> uploadImage(@RequestParam("file") MultipartFile file) {
        // 需要登录
        if (!isAuthenticated()) {
            UploadResultDTO result = UploadResultDTO.failure("未登录，请先登录");
            return ResponseEntity.status(401).body(result);
        }

        try {
            String fileUrl = fileStorageService.storeFile(file, "images");
            UploadResultDTO result = UploadResultDTO.success(
                    fileUrl,
                    file.getOriginalFilename(),
                    file.getSize(),
                    file.getContentType()
            );
            return ResponseEntity.ok(result);
        } catch (IllegalArgumentException e) {
            UploadResultDTO result = UploadResultDTO.failure(e.getMessage());
            return ResponseEntity.badRequest().body(result);
        } catch (Exception e) {
            UploadResultDTO result = UploadResultDTO.failure("上传失败: " + e.getMessage());
            return ResponseEntity.internalServerError().body(result);
        }
    }

    /**
     * POST /api/upload/image/avatar
     * 上传头像（需要登录）
     */
    @PostMapping("/image/avatar")
    public ResponseEntity<Map<String, Object>> uploadAvatar(@RequestParam("file") MultipartFile file) {
        Map<String, Object> result = new LinkedHashMap<>();

        // 需要登录
        String username = getCurrentUsername();
        if (username == null) {
            result.put("success", false);
            result.put("message", "未登录，请先登录");
            return ResponseEntity.status(401).body(result);
        }

        try {
            String fileUrl = fileStorageService.storeFile(file, "avatars");

            // 更新用户的头像URL
            Optional<AdminUser> userOpt = adminUserRepository.findByUsername(username);
            if (userOpt.isPresent()) {
                AdminUser user = userOpt.get();
                user.setAvatarUrl(fileUrl);
                adminUserRepository.save(user);
            }

            result.put("success", true);
            result.put("message", "头像上传成功");
            result.put("avatarUrl", fileUrl);
            result.put("username", username);
            return ResponseEntity.ok(result);
        } catch (IllegalArgumentException e) {
            result.put("success", false);
            result.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(result);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "上传失败: " + e.getMessage());
            return ResponseEntity.internalServerError().body(result);
        }
    }

    /**
     * POST /api/upload/image/news
     * 上传新闻图片（需要 ADMIN）
     */
    @PostMapping("/image/news")
    public ResponseEntity<UploadResultDTO> uploadNewsImage(@RequestParam("file") MultipartFile file) {
        // 需要 ADMIN
        if (!isAdmin()) {
            UploadResultDTO result = UploadResultDTO.failure("权限不足，需要管理员角色");
            return ResponseEntity.status(403).body(result);
        }

        try {
            String fileUrl = fileStorageService.storeFile(file, "news");
            UploadResultDTO result = UploadResultDTO.success(
                    fileUrl,
                    file.getOriginalFilename(),
                    file.getSize(),
                    file.getContentType()
            );
            return ResponseEntity.ok(result);
        } catch (IllegalArgumentException e) {
            UploadResultDTO result = UploadResultDTO.failure(e.getMessage());
            return ResponseEntity.badRequest().body(result);
        } catch (Exception e) {
            UploadResultDTO result = UploadResultDTO.failure("上传失败: " + e.getMessage());
            return ResponseEntity.internalServerError().body(result);
        }
    }

    // ============ 工具方法 ============

    private boolean isAuthenticated() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal());
    }

    private boolean isAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) return false;
        return auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
    }

    private String getCurrentUsername() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            return auth.getName();
        }
        return null;
    }
}
