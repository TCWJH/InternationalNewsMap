package com.mohong.newsmap.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * 文件存储服务
 * - 支持图片上传（JPG、PNG、GIF）
 * - 按日期组织目录结构（uploads/yyyy/MM/dd/）
 * - 自动生成唯一文件名（UUID + 原始扩展名）
 * - 文件大小和类型校验
 */
@Service
public class FileStorageService {

    /** 上传根目录（相对于应用运行目录） */
    @Value("${file.upload-dir:uploads}")
    private String uploadDir;

    /** 最大文件大小（默认 5MB） */
    @Value("${file.max-size:5242880}")
    private long maxFileSize;

    /** 应用上下文路径 */
    @Value("${server.servlet.context-path:}")
    private String contextPath;

    /** 允许的图片类型 */
    private static final String[] ALLOWED_CONTENT_TYPES = {
            "image/jpeg", "image/jpg", "image/png", "image/gif"
    };

    /** 允许的文件扩展名 */
    private static final String[] ALLOWED_EXTENSIONS = {
            ".jpg", ".jpeg", ".png", ".gif"
    };

    /**
     * 保存上传的文件
     * @param file 上传的文件
     * @param category 分类目录（如 "avatar", "news"）
     * @return 相对访问路径
     * @throws IOException 保存失败
     * @throws IllegalArgumentException 文件类型或大小不符合要求
     */
    public String storeFile(MultipartFile file, String category) throws IOException {
        // 1. 文件校验
        validateFile(file);

        // 2. 生成文件名
        String originalFilename = file.getOriginalFilename();
        // 消毒原始文件名：移除路径分隔符等特殊字符
        if (originalFilename != null) {
            originalFilename = originalFilename.replaceAll("[/\\\\:]", "");
        }
        String extension = getFileExtension(originalFilename);
        String newFilename = UUID.randomUUID().toString() + extension;

        // 3. 构建目录路径：uploads/category/yyyy/MM/dd/
        String datePath = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd"));
        Path targetDir = Paths.get(uploadDir, category, datePath);

        // 4. 创建目录（如果不存在）
        Files.createDirectories(targetDir);

        // 5. 保存文件
        Path targetPath = targetDir.resolve(newFilename);
        Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);

        // 6. 返回相对访问路径（包含上下文路径）
        String relativePath = String.format("/uploads/%s/%s/%s", category, datePath, newFilename);
        if (contextPath != null && !contextPath.isEmpty()) {
            return contextPath + relativePath;
        }
        return relativePath;
    }

    /**
     * 删除文件
     * @param fileUrl 相对访问路径
     * @return 是否删除成功
     */
    public boolean deleteFile(String fileUrl) {
        try {
            if (fileUrl == null || fileUrl.isEmpty()) {
                return false;
            }

            // 去除前导斜杠和静态资源前缀
            String normalized = fileUrl.startsWith("/") ? fileUrl.substring(1) : fileUrl;
            if (normalized.startsWith("uploads/")) {
                normalized = normalized.substring("uploads/".length());
            }

            // 防止路径遍历攻击：拒绝包含..或:的路径
            if (normalized.contains("..") || normalized.contains(":")) {
                return false;
            }

            // 构建路径并规范化
            Path filePath = Paths.get(uploadDir, normalized).normalize().toAbsolutePath();
            Path uploadRoot = Paths.get(uploadDir).normalize().toAbsolutePath();

            // 验证最终路径仍在上传目录内
            if (!filePath.startsWith(uploadRoot)) {
                return false;
            }

            return Files.deleteIfExists(filePath);
        } catch (IOException e) {
            return false;
        }
    }

    /**
     * 校验文件
     */
    private void validateFile(MultipartFile file) {
        if (file.isEmpty()) {
            throw new IllegalArgumentException("文件不能为空");
        }

        // 大小校验
        if (file.getSize() > maxFileSize) {
            throw new IllegalArgumentException("文件大小超过限制 (最大 " + (maxFileSize / 1024 / 1024) + "MB)");
        }

        // Content-Type 校验
        String contentType = file.getContentType();
        if (!isAllowedContentType(contentType)) {
            throw new IllegalArgumentException("不支持的文件类型: " + contentType);
        }

        // 扩展名校验
        String extension = getFileExtension(file.getOriginalFilename());
        if (!isAllowedExtension(extension)) {
            throw new IllegalArgumentException("不支持的文件扩展名: " + extension);
        }
    }

    private boolean isAllowedContentType(String contentType) {
        if (contentType == null) return false;
        for (String allowed : ALLOWED_CONTENT_TYPES) {
            if (allowed.equalsIgnoreCase(contentType)) return true;
        }
        return false;
    }

    private boolean isAllowedExtension(String extension) {
        if (extension == null) return false;
        for (String allowed : ALLOWED_EXTENSIONS) {
            if (allowed.equalsIgnoreCase(extension)) return true;
        }
        return false;
    }

    private String getFileExtension(String filename) {
        if (filename == null || filename.isEmpty()) return "";
        int lastDot = filename.lastIndexOf('.');
        return lastDot > 0 ? filename.substring(lastDot) : "";
    }

    /**
     * 获取上传根目录的绝对路径
     */
    public Path getUploadRootPath() {
        return Paths.get(uploadDir).toAbsolutePath();
    }
}
