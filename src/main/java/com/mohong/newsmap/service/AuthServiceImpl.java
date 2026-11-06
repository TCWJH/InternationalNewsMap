package com.mohong.newsmap.service;

import com.mohong.newsmap.repository.AdminUserRepository;
import com.mohong.newsmap.dto.ChangePasswordRequest;
import com.mohong.newsmap.dto.UpdateProfileRequest;
import com.mohong.newsmap.dto.UserProfileDTO;
import com.mohong.newsmap.entity.AdminUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * 认证服务真实实现（代理模式中的 RealSubject）。
 * 包含用户登录验证、注册、信息修改等核心业务逻辑。
 */
@Service
public class AuthServiceImpl {

    private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);

    /**
     * 开发模式开关：未接入真实邮件/短信服务时，
     * 将验证码回传给前端便于联调（生产环境务必关闭，并接入真实发送通道）。
     */
    @Value("${app.verify-code.debug:true}")
    private boolean verifyCodeDebug;

    private final AdminUserRepository adminUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final CaptchaService captchaService;
    private final VerifyCodeService verifyCodeService;

    public AuthServiceImpl(AdminUserRepository adminUserRepository,
                           PasswordEncoder passwordEncoder,
                           CaptchaService captchaService,
                           VerifyCodeService verifyCodeService) {
        this.adminUserRepository = adminUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.captchaService = captchaService;
        this.verifyCodeService = verifyCodeService;
    }

    // ============ 认证 ============

    public Map<String, Object> login(String username, String password,
                                     String captchaKey, String captchaCode) {
        Map<String, Object> result = new LinkedHashMap<>();

        // 1. 验证码校验
        if (!captchaService.validateCaptcha(captchaKey, captchaCode)) {
            result.put("success", false);
            result.put("message", "验证码错误或已过期");
            return result;
        }

        // 2. 用户名查找
        Optional<AdminUser> userOpt = adminUserRepository.findByUsername(username);
        if (userOpt.isEmpty()) {
            result.put("success", false);
            result.put("message", "用户名或密码错误");
            return result;
        }

        // 3. 密码校验
        AdminUser user = userOpt.get();
        if (!passwordEncoder.matches(password, user.getPassword())) {
            result.put("success", false);
            result.put("message", "用户名或密码错误");
            return result;
        }

        // 4. 账号状态检查
        if (user.getEnabled() == null || !user.getEnabled()) {
            result.put("success", false);
            result.put("message", "账号已被禁用，请联系管理员");
            return result;
        }

        // 5. 登录成功
        result.put("success", true);
        result.put("message", "登录成功");
        result.put("username", user.getUsername());
        result.put("role", user.getRole());
        return result;
    }

    @Transactional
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

    // ============ 验证码免密登录 ============

    public Map<String, Object> sendVerifyCode(String type, String identifier) {
        Map<String, Object> result = new LinkedHashMap<>();

        if (identifier == null || identifier.trim().isEmpty()) {
            result.put("success", false);
            result.put("message", type.equals("email") ? "邮箱不能为空" : "手机号不能为空");
            return result;
        }
        final String id = identifier.trim();

        // 格式校验
        if ("email".equals(type)) {
            if (!id.matches("^[\\w.-]+@[\\w.-]+\\.[a-zA-Z]{2,}$")) {
                result.put("success", false);
                result.put("message", "邮箱格式不正确");
                return result;
            }
        } else if ("phone".equals(type)) {
            if (!id.matches("^1[3-9]\\d{9}$")) {
                result.put("success", false);
                result.put("message", "手机号格式不正确");
                return result;
            }
        } else {
            result.put("success", false);
            result.put("message", "不支持的验证码类型");
            return result;
        }

        // 检查用户是否存在
        boolean exists;
        if ("email".equals(type)) {
            exists = adminUserRepository.existsByEmail(id);
        } else {
            exists = adminUserRepository.existsByPhone(id);
        }
        if (!exists) {
            result.put("success", false);
            result.put("message", "该账号尚未注册");
            return result;
        }

        // 生成验证码（已存入缓存；当前未接入邮件/短信通道）
        String code = verifyCodeService.generateCode(id);
        // 验证码只在开发模式（verifyCodeDebug）下记日志，且降为 debug 级别，避免生产日志泄露
        log.debug("[开发模式] 免密登录验证码 -> {}: {}", id, code);

        result.put("success", true);
        result.put("message", verifyCodeDebug
                ? "验证码已生成（开发模式：验证码已返回 debugCode 字段）"
                : "验证码已发送");
        result.put("expireMinutes", 10);
        // 开发模式：把验证码回传给前端，方便没有邮件服务的本地联调
        if (verifyCodeDebug) {
            result.put("debugCode", code);
        }
        return result;
    }

    public Map<String, Object> loginWithoutPassword(String type, String identifier, String verifyCode) {
        Map<String, Object> result = new LinkedHashMap<>();

        if (identifier == null || identifier.trim().isEmpty()) {
            result.put("success", false);
            result.put("message", "请输入邮箱或手机号");
            return result;
        }
        final String id = identifier.trim();

        // 验证码校验
        if (!verifyCodeService.validateCode(id, verifyCode)) {
            result.put("success", false);
            result.put("message", "验证码错误或已过期");
            return result;
        }

        // 查找用户
        Optional<AdminUser> userOpt;
        if ("email".equals(type)) {
            userOpt = adminUserRepository.findByEmail(id);
        } else {
            userOpt = adminUserRepository.findByPhone(id);
        }

        if (userOpt.isEmpty()) {
            result.put("success", false);
            result.put("message", "该账号尚未注册");
            return result;
        }

        AdminUser user = userOpt.get();

        // 账号状态检查
        if (user.getEnabled() == null || !user.getEnabled()) {
            result.put("success", false);
            result.put("message", "账号已被禁用，请联系管理员");
            return result;
        }

        // 登录成功
        result.put("success", true);
        result.put("message", "登录成功");
        result.put("username", user.getUsername());
        result.put("role", user.getRole());
        return result;
    }

    // ============ 查询 ============

    public Optional<AdminUser> findById(Long id) {
        return adminUserRepository.findById(id);
    }

    public UserProfileDTO getUserProfile(String username) {
        AdminUser user = adminUserRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("用户不存在: " + username));
        return toProfileDTO(user);
    }

    public boolean existsByUsername(String username) {
        return adminUserRepository.existsByUsername(username);
    }

    public boolean existsByEmail(String email) {
        return adminUserRepository.existsByEmail(email);
    }

    public boolean existsByPhone(String phone) {
        return adminUserRepository.existsByPhone(phone);
    }

    public List<AdminUser> findAllUsers() {
        return adminUserRepository.findAll();
    }

    public Map<String, Object> getUserStatistics() {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalUsers", adminUserRepository.count());

        List<Object[]> roleCounts = adminUserRepository.countByRole();
        Map<String, Long> roleMap = new LinkedHashMap<>();
        for (Object[] row : roleCounts) {
            roleMap.put(String.valueOf(row[0]), ((Number) row[1]).longValue());
        }
        stats.put("roleDistribution", roleMap);
        return stats;
    }

    // ============ 修改 ============

    @Transactional
    public Map<String, Object> updateProfile(String username, UpdateProfileRequest request) {
        Map<String, Object> result = new LinkedHashMap<>();

        AdminUser user = adminUserRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("用户不存在: " + username));

        // 邮箱修改
        if (request.getEmail() != null) {
            String newEmail = request.getEmail().trim();
            if (newEmail.isEmpty()) {
                user.setEmail(null);
            } else {
                if (!newEmail.matches("^[\\w.-]+@[\\w.-]+\\.[a-zA-Z]{2,}$")) {
                    result.put("success", false);
                    result.put("message", "邮箱格式不正确");
                    return result;
                }
                // 唯一性校验（排除自身）
                if (!newEmail.equals(user.getEmail()) && adminUserRepository.existsByEmail(newEmail)) {
                    result.put("success", false);
                    result.put("message", "邮箱已被占用");
                    return result;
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
                    return result;
                }
                if (!newPhone.equals(user.getPhone()) && adminUserRepository.existsByPhone(newPhone)) {
                    result.put("success", false);
                    result.put("message", "手机号已被占用");
                    return result;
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

        adminUserRepository.save(user);

        result.put("success", true);
        result.put("message", "信息修改成功");
        result.put("profile", toProfileDTO(user));
        return result;
    }

    @Transactional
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

    @Transactional
    public Map<String, Object> adminUpdateUser(Long userId, UpdateProfileRequest request) {
        Map<String, Object> result = new LinkedHashMap<>();

        AdminUser user = adminUserRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("用户不存在: " + userId));

        // 邮箱
        if (request.getEmail() != null) {
            String newEmail = request.getEmail().trim();
            if (newEmail.isEmpty()) {
                user.setEmail(null);
            } else {
                if (!newEmail.matches("^[\\w.-]+@[\\w.-]+\\.[a-zA-Z]{2,}$")) {
                    result.put("success", false);
                    result.put("message", "邮箱格式不正确");
                    return result;
                }
                if (!newEmail.equals(user.getEmail()) && adminUserRepository.existsByEmail(newEmail)) {
                    result.put("success", false);
                    result.put("message", "邮箱已被占用");
                    return result;
                }
                user.setEmail(newEmail);
            }
        }

        // 手机号
        if (request.getPhone() != null) {
            String newPhone = request.getPhone().trim();
            if (newPhone.isEmpty()) {
                user.setPhone(null);
            } else {
                if (!newPhone.matches("^1[3-9]\\d{9}$")) {
                    result.put("success", false);
                    result.put("message", "手机号格式不正确");
                    return result;
                }
                if (!newPhone.equals(user.getPhone()) && adminUserRepository.existsByPhone(newPhone)) {
                    result.put("success", false);
                    result.put("message", "手机号已被占用");
                    return result;
                }
                user.setPhone(newPhone);
            }
        }

        // 地址
        if (request.getAddress() != null) {
            user.setAddress(request.getAddress().trim());
        }

        // 头像 URL
        if (request.getAvatarUrl() != null) {
            String newAvatarUrl = request.getAvatarUrl().trim();
            if (newAvatarUrl.isEmpty()) {
                user.setAvatarUrl(null);
            } else {
                user.setAvatarUrl(newAvatarUrl);
            }
        }

        adminUserRepository.save(user);

        result.put("success", true);
        result.put("message", "用户信息修改成功");
        result.put("profile", toProfileDTO(user));
        return result;
    }

    @Transactional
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
