package com.mohong.newsmap.service;

import com.mohong.newsmap.entity.AdminUser;
import com.mohong.newsmap.repository.AdminUserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * 验证码免密登录外观：验证码发送（邮箱/手机号）与验证码登录。
 *
 * <p>由 {@link AuthServiceImpl} 构造时装配（不注册为 Spring Bean）。
 * “开发模式是否回传验证码”的开关由 AuthServiceImpl 通过 {@code @Value} 注入后按调用传入，
 * 这样协作类不会持有第二份配置副本，也不会受 @Value 字段注入时序影响。
 */
public class VerifyCodeFacade {

    private static final Logger log = LoggerFactory.getLogger(VerifyCodeFacade.class);

    private final AdminUserRepository adminUserRepository;
    private final VerifyCodeService verifyCodeService;

    public VerifyCodeFacade(AdminUserRepository adminUserRepository,
                            VerifyCodeService verifyCodeService) {
        this.adminUserRepository = adminUserRepository;
        this.verifyCodeService = verifyCodeService;
    }

    /**
     * 生成并“发送”免密登录验证码（当前未接入真实邮件/短信通道）。
     *
     * @param type         验证码类型：email / phone
     * @param identifier   邮箱或手机号
     * @param debugEnabled 开发模式开关：为 true 时把验证码通过 debugCode 回传给前端
     */
    public Map<String, Object> sendVerifyCode(String type, String identifier, boolean debugEnabled) {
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
        // 验证码只记 debug 级别日志，避免生产日志泄露
        log.debug("[开发模式] 免密登录验证码 -> {}: {}", id, code);

        result.put("success", true);
        result.put("message", debugEnabled
                ? "验证码已生成（开发模式：验证码已返回 debugCode 字段）"
                : "验证码已发送");
        result.put("expireMinutes", 10);
        // 开发模式：把验证码回传给前端，方便没有邮件服务的本地联调
        if (debugEnabled) {
            result.put("debugCode", code);
        }
        return result;
    }

    /**
     * 验证码免密登录：校验一次性验证码，并检查账号存在与启用状态。
     */
    public Map<String, Object> loginWithoutPassword(String type, String identifier, String verifyCode) {
        Map<String, Object> result = new LinkedHashMap<>();

        if (identifier == null || identifier.trim().isEmpty()) {
            result.put("success", false);
            result.put("message", "请输入邮箱或手机号");
            return result;
        }
        final String id = identifier.trim();

        // 验证码校验（一次性消费，成功后即失效）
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
}
