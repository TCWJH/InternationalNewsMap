package com.mohong.newsmap.service;

import com.mohong.newsmap.dto.ChangePasswordRequest;
import com.mohong.newsmap.dto.UpdateProfileRequest;
import com.mohong.newsmap.dto.UserProfileDTO;
import com.mohong.newsmap.entity.AdminUser;
import com.mohong.newsmap.repository.AdminUserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 认证服务真实实现（代理模式中的 RealSubject）。
 * 包含用户登录验证、注册、信息修改等核心业务逻辑。
 *
 * <p>为避免单文件过长，具体实现按职责拆分到同包协作类，本类只保留对外 API 编排与事务边界：
 * <ul>
 *   <li>{@link AuthCredentialService}：注册校验、密码修改与重置</li>
 *   <li>{@link AuthProfileService}：用户资料读取与修改</li>
 *   <li>{@link VerifyCodeFacade}：免密登录验证码的发送与校验</li>
 *   <li>{@link AuthQueryService}：只读查询与统计</li>
 * </ul>
 *
 * <p>协作类不注册为 Spring Bean，由本类构造器统一装配，因此本类构造器签名保持不变，
 * 依赖仍然全部通过构造器注入。
 */
@Service
public class AuthServiceImpl {

    /**
     * 开发模式开关：未接入真实邮件/短信服务时，
     * 将验证码回传给前端便于联调（生产环境务必关闭，并接入真实发送通道）。
     */
    @Value("${app.verify-code.debug:true}")
    private boolean verifyCodeDebug;

    private final AdminUserRepository adminUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final CaptchaService captchaService;

    private final AuthCredentialService credentialService;
    private final AuthProfileService profileService;
    private final VerifyCodeFacade verifyCodeFacade;
    private final AuthQueryService queryService;

    public AuthServiceImpl(AdminUserRepository adminUserRepository,
                           PasswordEncoder passwordEncoder,
                           CaptchaService captchaService,
                           VerifyCodeService verifyCodeService) {
        this.adminUserRepository = adminUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.captchaService = captchaService;
        this.credentialService = new AuthCredentialService(adminUserRepository, passwordEncoder);
        this.profileService = new AuthProfileService(adminUserRepository);
        this.verifyCodeFacade = new VerifyCodeFacade(adminUserRepository, verifyCodeService);
        this.queryService = new AuthQueryService(adminUserRepository);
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

    // ============ 注册 / 验证码免密登录 ============

    @Transactional
    public Map<String, Object> register(String username, String password,
                                        String email, String phone) {
        return credentialService.register(username, password, email, phone);
    }

    public Map<String, Object> sendVerifyCode(String type, String identifier) {
        // 开发模式开关在本类由 @Value 注入，作为参数传入协作类（协作类非 Spring Bean，无法自行注入配置）
        return verifyCodeFacade.sendVerifyCode(type, identifier, verifyCodeDebug);
    }

    public Map<String, Object> loginWithoutPassword(String type, String identifier, String verifyCode) {
        return verifyCodeFacade.loginWithoutPassword(type, identifier, verifyCode);
    }

    // ============ 查询 ============

    public Optional<AdminUser> findById(Long id) {
        return queryService.findById(id);
    }

    public UserProfileDTO getUserProfile(String username) {
        return profileService.getUserProfile(username);
    }

    public boolean existsByUsername(String username) {
        return queryService.existsByUsername(username);
    }

    public boolean existsByEmail(String email) {
        return queryService.existsByEmail(email);
    }

    public boolean existsByPhone(String phone) {
        return queryService.existsByPhone(phone);
    }

    public List<AdminUser> findAllUsers() {
        return queryService.findAllUsers();
    }

    public Map<String, Object> getUserStatistics() {
        return queryService.getUserStatistics();
    }

    // ============ 修改 ============

    @Transactional
    public Map<String, Object> updateProfile(String username, UpdateProfileRequest request) {
        return profileService.updateProfile(username, request);
    }

    @Transactional
    public Map<String, Object> changePassword(String username, ChangePasswordRequest request) {
        return credentialService.changePassword(username, request);
    }

    @Transactional
    public Map<String, Object> adminUpdateUser(Long userId, UpdateProfileRequest request) {
        return profileService.adminUpdateUser(userId, request);
    }

    @Transactional
    public Map<String, Object> adminResetPassword(Long userId, String newPassword) {
        return credentialService.adminResetPassword(userId, newPassword);
    }
}
