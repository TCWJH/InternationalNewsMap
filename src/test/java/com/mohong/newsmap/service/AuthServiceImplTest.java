package com.mohong.newsmap.service;

import com.mohong.newsmap.dto.ChangePasswordRequest;
import com.mohong.newsmap.dto.UpdateProfileRequest;
import com.mohong.newsmap.dto.UserProfileDTO;
import com.mohong.newsmap.entity.AdminUser;
import com.mohong.newsmap.repository.AdminUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.lang.reflect.Field;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * AuthServiceImpl 纯 Mockito 单元测试（不启动 Spring 上下文、不连数据库）。
 *
 * <p>覆盖登录、注册、改密、验证码发送/免密登录、资料读写、用户统计的主路径与失败分支。
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock
    private AdminUserRepository adminUserRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private CaptchaService captchaService;

    @Mock
    private VerifyCodeService verifyCodeService;

    private AuthServiceImpl authService;

    @BeforeEach
    void setUp() {
        authService = new AuthServiceImpl(adminUserRepository, passwordEncoder, captchaService, verifyCodeService);
    }

    // ============ login ============

    @Test
    @DisplayName("login: 验证码错误直接返回，不查库")
    void loginRejectsInvalidCaptcha() {
        when(captchaService.validateCaptcha("key", "wrong")).thenReturn(false);

        Map<String, Object> result = authService.login("alice", "secret", "key", "wrong");

        assertEquals(Boolean.FALSE, result.get("success"));
        assertEquals("验证码错误或已过期", result.get("message"));
        verifyNoInteractions(adminUserRepository, passwordEncoder);
    }

    @Test
    @DisplayName("login: 用户不存在返回模糊错误")
    void loginRejectsUnknownUser() {
        when(captchaService.validateCaptcha("key", "1234")).thenReturn(true);
        when(adminUserRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        Map<String, Object> result = authService.login("ghost", "secret", "key", "1234");

        assertEquals(Boolean.FALSE, result.get("success"));
        assertEquals("用户名或密码错误", result.get("message"));
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    @DisplayName("login: 密码不匹配返回模糊错误")
    void loginRejectsWrongPassword() {
        when(captchaService.validateCaptcha("key", "1234")).thenReturn(true);
        when(adminUserRepository.findByUsername("alice")).thenReturn(Optional.of(user("alice", "ENC")));
        when(passwordEncoder.matches("bad", "ENC")).thenReturn(false);

        Map<String, Object> result = authService.login("alice", "bad", "key", "1234");

        assertEquals(Boolean.FALSE, result.get("success"));
        assertEquals("用户名或密码错误", result.get("message"));
    }

    @Test
    @DisplayName("login: 已禁用账号被拒绝")
    void loginRejectsDisabledUser() {
        AdminUser disabled = user("alice", "ENC");
        disabled.setEnabled(false);
        when(captchaService.validateCaptcha("key", "1234")).thenReturn(true);
        when(adminUserRepository.findByUsername("alice")).thenReturn(Optional.of(disabled));
        when(passwordEncoder.matches("secret", "ENC")).thenReturn(true);

        Map<String, Object> result = authService.login("alice", "secret", "key", "1234");

        assertEquals(Boolean.FALSE, result.get("success"));
        assertEquals("账号已被禁用，请联系管理员", result.get("message"));
    }

    @Test
    @DisplayName("login: enabled 为 null 视为禁用")
    void loginRejectsUserWithNullEnabled() {
        AdminUser user = user("alice", "ENC");
        user.setEnabled(null);
        when(captchaService.validateCaptcha("key", "1234")).thenReturn(true);
        when(adminUserRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("secret", "ENC")).thenReturn(true);

        Map<String, Object> result = authService.login("alice", "secret", "key", "1234");

        assertEquals(Boolean.FALSE, result.get("success"));
        assertEquals("账号已被禁用，请联系管理员", result.get("message"));
    }

    @Test
    @DisplayName("login: 成功返回用户名与角色")
    void loginSucceeds() {
        AdminUser user = user("alice", "ENC");
        user.setRole("ADMIN");
        when(captchaService.validateCaptcha("key", "1234")).thenReturn(true);
        when(adminUserRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("secret", "ENC")).thenReturn(true);

        Map<String, Object> result = authService.login("alice", "secret", "key", "1234");

        assertEquals(Boolean.TRUE, result.get("success"));
        assertEquals("登录成功", result.get("message"));
        assertEquals("alice", result.get("username"));
        assertEquals("ADMIN", result.get("role"));
    }

    // ============ register ============

    @Test
    @DisplayName("register: 空用户名被拒绝")
    void registerRejectsBlankUsername() {
        Map<String, Object> result = authService.register("   ", "secret123", null, null);

        assertEquals(Boolean.FALSE, result.get("success"));
        assertEquals("用户名不能为空", result.get("message"));
        verifyNoInteractions(adminUserRepository, passwordEncoder);
    }

    @Test
    @DisplayName("register: 用户名过短被拒绝")
    void registerRejectsShortUsername() {
        Map<String, Object> result = authService.register("ab", "secret123", null, null);

        assertEquals(Boolean.FALSE, result.get("success"));
        assertEquals("用户名长度应为 3-50 字符", result.get("message"));
        verifyNoInteractions(adminUserRepository);
    }

    @Test
    @DisplayName("register: 用户名已存在被拒绝")
    void registerRejectsTakenUsername() {
        when(adminUserRepository.existsByUsername("alice")).thenReturn(true);

        Map<String, Object> result = authService.register("alice", "secret123", null, null);

        assertEquals(Boolean.FALSE, result.get("success"));
        assertEquals("用户名已被占用", result.get("message"));
        verify(adminUserRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    @DisplayName("register: 密码过短被拒绝")
    void registerRejectsShortPassword() {
        when(adminUserRepository.existsByUsername("alice")).thenReturn(false);

        Map<String, Object> result = authService.register("alice", "12345", null, null);

        assertEquals(Boolean.FALSE, result.get("success"));
        assertEquals("密码长度不能少于 6 位", result.get("message"));
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    @DisplayName("register: 非法邮箱被拒绝")
    void registerRejectsInvalidEmail() {
        when(adminUserRepository.existsByUsername("alice")).thenReturn(false);

        Map<String, Object> result = authService.register("alice", "secret123", "not-an-email", null);

        assertEquals(Boolean.FALSE, result.get("success"));
        assertEquals("邮箱格式不正确", result.get("message"));
    }

    @Test
    @DisplayName("register: 邮箱已被占用")
    void registerRejectsTakenEmail() {
        when(adminUserRepository.existsByUsername("alice")).thenReturn(false);
        when(adminUserRepository.existsByEmail("taken@example.com")).thenReturn(true);

        Map<String, Object> result = authService.register("alice", "secret123", "taken@example.com", null);

        assertEquals(Boolean.FALSE, result.get("success"));
        assertEquals("邮箱已被占用", result.get("message"));
    }

    @Test
    @DisplayName("register: 非法手机号被拒绝")
    void registerRejectsInvalidPhone() {
        when(adminUserRepository.existsByUsername("alice")).thenReturn(false);
        when(adminUserRepository.existsByEmail("alice@example.com")).thenReturn(false);

        Map<String, Object> result = authService.register("alice", "secret123", "alice@example.com", "12345");

        assertEquals(Boolean.FALSE, result.get("success"));
        assertEquals("手机号格式不正确", result.get("message"));
    }

    @Test
    @DisplayName("register: 手机号已被占用")
    void registerRejectsTakenPhone() {
        when(adminUserRepository.existsByUsername("alice")).thenReturn(false);
        when(adminUserRepository.existsByEmail("alice@example.com")).thenReturn(false);
        when(adminUserRepository.existsByPhone("13800138000")).thenReturn(true);

        Map<String, Object> result = authService.register("alice", "secret123", "alice@example.com", "13800138000");

        assertEquals(Boolean.FALSE, result.get("success"));
        assertEquals("手机号已被占用", result.get("message"));
    }

    @Test
    @DisplayName("register: 成功时写库字段正确（编码密码 / USER / enabled）")
    void registerCreatesUserWithEncodedPassword() {
        when(adminUserRepository.existsByUsername("carol")).thenReturn(false);
        when(adminUserRepository.existsByEmail("carol@example.com")).thenReturn(false);
        when(adminUserRepository.existsByPhone("13800138000")).thenReturn(false);
        when(passwordEncoder.encode("secret123")).thenReturn("ENC");

        Map<String, Object> result = authService.register("  carol  ", "secret123", " carol@example.com ", "13800138000 ");

        assertEquals(Boolean.TRUE, result.get("success"));
        assertEquals("注册成功，请登录", result.get("message"));
        assertEquals("carol", result.get("username"));

        ArgumentCaptor<AdminUser> captor = ArgumentCaptor.forClass(AdminUser.class);
        verify(adminUserRepository).save(captor.capture());
        AdminUser saved = captor.getValue();
        assertEquals("carol", saved.getUsername());
        assertEquals("ENC", saved.getPassword());
        assertEquals("USER", saved.getRole());
        assertEquals(Boolean.TRUE, saved.getEnabled());
        assertEquals("carol@example.com", saved.getEmail());
        assertEquals("13800138000", saved.getPhone());
    }

    @Test
    @DisplayName("register: 邮箱/手机号为空时不写这两个字段")
    void registerSkipsOptionalContactFields() {
        when(adminUserRepository.existsByUsername("bob")).thenReturn(false);
        when(passwordEncoder.encode("secret123")).thenReturn("ENC");

        Map<String, Object> result = authService.register("bob", "secret123", "", null);

        assertEquals(Boolean.TRUE, result.get("success"));
        ArgumentCaptor<AdminUser> captor = ArgumentCaptor.forClass(AdminUser.class);
        verify(adminUserRepository).save(captor.capture());
        assertNull(captor.getValue().getEmail());
        assertNull(captor.getValue().getPhone());
    }

    // ============ changePassword ============

    @Test
    @DisplayName("changePassword: 旧密码为空被拒绝")
    void changePasswordRejectsBlankOldPassword() {
        Map<String, Object> result = authService.changePassword("alice",
                changePassword("", "newpass1", "newpass1"));

        assertEquals(Boolean.FALSE, result.get("success"));
        assertEquals("旧密码不能为空", result.get("message"));
        verifyNoInteractions(adminUserRepository);
    }

    @Test
    @DisplayName("changePassword: 新密码过短被拒绝")
    void changePasswordRejectsShortNewPassword() {
        Map<String, Object> result = authService.changePassword("alice",
                changePassword("oldpass", "12345", "12345"));

        assertEquals(Boolean.FALSE, result.get("success"));
        assertEquals("新密码长度不能少于 6 位", result.get("message"));
        verifyNoInteractions(adminUserRepository);
    }

    @Test
    @DisplayName("changePassword: 两次新密码不一致被拒绝")
    void changePasswordRejectsConfirmMismatch() {
        Map<String, Object> result = authService.changePassword("alice",
                changePassword("oldpass", "newpass1", "newpass2"));

        assertEquals(Boolean.FALSE, result.get("success"));
        assertEquals("两次输入的新密码不一致", result.get("message"));
        verifyNoInteractions(adminUserRepository);
    }

    @Test
    @DisplayName("changePassword: 用户不存在抛出 IllegalArgumentException")
    void changePasswordThrowsWhenUserMissing() {
        when(adminUserRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> authService.changePassword("ghost", changePassword("oldpass", "newpass1", "newpass1")));

        assertTrue(ex.getMessage().contains("用户不存在"));
    }

    @Test
    @DisplayName("changePassword: 旧密码不匹配")
    void changePasswordRejectsWrongOldPassword() {
        when(adminUserRepository.findByUsername("alice")).thenReturn(Optional.of(user("alice", "OLD")));
        when(passwordEncoder.matches("wrong", "OLD")).thenReturn(false);

        Map<String, Object> result = authService.changePassword("alice",
                changePassword("wrong", "newpass1", "newpass1"));

        assertEquals(Boolean.FALSE, result.get("success"));
        assertEquals("旧密码错误", result.get("message"));
        verify(adminUserRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    @DisplayName("changePassword: 新密码不能与旧密码相同")
    void changePasswordRejectsSameAsOld() {
        when(adminUserRepository.findByUsername("alice")).thenReturn(Optional.of(user("alice", "OLD")));
        when(passwordEncoder.matches("samepass", "OLD")).thenReturn(true);

        Map<String, Object> result = authService.changePassword("alice",
                changePassword("samepass", "samepass", "samepass"));

        assertEquals(Boolean.FALSE, result.get("success"));
        assertEquals("新密码不能与旧密码相同", result.get("message"));
        verify(adminUserRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    @DisplayName("changePassword: 成功时写入编码后的新密码")
    void changePasswordSucceeds() {
        AdminUser user = user("alice", "OLD");
        when(adminUserRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("oldpass", "OLD")).thenReturn(true);
        when(passwordEncoder.matches("newpass1", "OLD")).thenReturn(false);
        when(passwordEncoder.encode("newpass1")).thenReturn("NEW");

        Map<String, Object> result = authService.changePassword("alice",
                changePassword("oldpass", "newpass1", "newpass1"));

        assertEquals(Boolean.TRUE, result.get("success"));
        assertEquals("密码修改成功", result.get("message"));
        assertEquals("NEW", user.getPassword());
        verify(adminUserRepository).save(user);
    }

    @Test
    @DisplayName("changePassword: 管理员重置密码长度校验")
    void adminResetPasswordRejectsShortPassword() {
        Map<String, Object> result = authService.adminResetPassword(9L, "123");

        assertEquals(Boolean.FALSE, result.get("success"));
        assertEquals("新密码长度不能少于 6 位", result.get("message"));
        verifyNoInteractions(adminUserRepository);
    }

    @Test
    @DisplayName("changePassword: 管理员重置密码成功")
    void adminResetPasswordSucceeds() {
        AdminUser user = user("alice", "OLD");
        when(adminUserRepository.findById(9L)).thenReturn(Optional.of(user));
        when(passwordEncoder.encode("newpass1")).thenReturn("NEW");

        Map<String, Object> result = authService.adminResetPassword(9L, "newpass1");

        assertEquals(Boolean.TRUE, result.get("success"));
        assertEquals("密码重置成功", result.get("message"));
        assertEquals("NEW", user.getPassword());
        verify(adminUserRepository).save(user);
    }

    // ============ sendVerifyCode ============

    @Test
    @DisplayName("sendVerifyCode: 邮箱为空被拒绝")
    void sendVerifyCodeRejectsBlankEmail() {
        Map<String, Object> result = authService.sendVerifyCode("email", "   ");

        assertEquals(Boolean.FALSE, result.get("success"));
        assertEquals("邮箱不能为空", result.get("message"));
        verifyNoInteractions(verifyCodeService, adminUserRepository);
    }

    @Test
    @DisplayName("sendVerifyCode: 邮箱格式非法被拒绝")
    void sendVerifyCodeRejectsInvalidEmail() {
        Map<String, Object> result = authService.sendVerifyCode("email", "bad-email");

        assertEquals(Boolean.FALSE, result.get("success"));
        assertEquals("邮箱格式不正确", result.get("message"));
        verifyNoInteractions(verifyCodeService);
    }

    @Test
    @DisplayName("sendVerifyCode: 未注册邮箱被拒绝")
    void sendVerifyCodeRejectsUnregisteredEmail() {
        when(adminUserRepository.existsByEmail("nobody@example.com")).thenReturn(false);

        Map<String, Object> result = authService.sendVerifyCode("email", "nobody@example.com");

        assertEquals(Boolean.FALSE, result.get("success"));
        assertEquals("该账号尚未注册", result.get("message"));
        verifyNoInteractions(verifyCodeService);
    }

    @Test
    @DisplayName("sendVerifyCode: 不支持的验证码类型")
    void sendVerifyCodeRejectsUnsupportedType() {
        Map<String, Object> result = authService.sendVerifyCode("wechat", "someone");

        assertEquals(Boolean.FALSE, result.get("success"));
        assertEquals("不支持的验证码类型", result.get("message"));
    }

    @Test
    @DisplayName("sendVerifyCode: 开发模式回传 debugCode 与有效期")
    void sendVerifyCodeReturnsDebugCodeInDebugMode() throws Exception {
        enableDebugMode(true);
        when(adminUserRepository.existsByEmail("alice@example.com")).thenReturn(true);
        when(verifyCodeService.generateCode("alice@example.com")).thenReturn("123456");

        Map<String, Object> result = authService.sendVerifyCode("email", " alice@example.com ");

        assertEquals(Boolean.TRUE, result.get("success"));
        assertEquals(10, result.get("expireMinutes"));
        assertEquals("123456", result.get("debugCode"));
        assertTrue(String.valueOf(result.get("message")).contains("开发模式"));
    }

    @Test
    @DisplayName("sendVerifyCode: 非开发模式不回传 debugCode")
    void sendVerifyCodeHidesDebugCodeOutsideDebugMode() {
        when(adminUserRepository.existsByPhone("13800138000")).thenReturn(true);
        when(verifyCodeService.generateCode("13800138000")).thenReturn("654321");

        Map<String, Object> result = authService.sendVerifyCode("phone", "13800138000");

        assertEquals(Boolean.TRUE, result.get("success"));
        assertEquals("验证码已发送", result.get("message"));
        assertFalse(result.containsKey("debugCode"));
    }

    // ============ loginWithoutPassword ============

    @Test
    @DisplayName("loginWithoutPassword: 标识为空被拒绝")
    void loginWithoutPasswordRejectsBlankIdentifier() {
        Map<String, Object> result = authService.loginWithoutPassword("email", " ", "123456");

        assertEquals(Boolean.FALSE, result.get("success"));
        assertEquals("请输入邮箱或手机号", result.get("message"));
        verifyNoInteractions(verifyCodeService, adminUserRepository);
    }

    @Test
    @DisplayName("loginWithoutPassword: 验证码错误")
    void loginWithoutPasswordRejectsInvalidCode() {
        when(verifyCodeService.validateCode("alice@example.com", "000000")).thenReturn(false);

        Map<String, Object> result = authService.loginWithoutPassword("email", "alice@example.com", "000000");

        assertEquals(Boolean.FALSE, result.get("success"));
        assertEquals("验证码错误或已过期", result.get("message"));
        verify(adminUserRepository, never()).findByEmail(anyString());
    }

    @Test
    @DisplayName("loginWithoutPassword: 账号未注册")
    void loginWithoutPasswordRejectsUnregisteredAccount() {
        when(verifyCodeService.validateCode("alice@example.com", "123456")).thenReturn(true);
        when(adminUserRepository.findByEmail("alice@example.com")).thenReturn(Optional.empty());

        Map<String, Object> result = authService.loginWithoutPassword("email", "alice@example.com", "123456");

        assertEquals(Boolean.FALSE, result.get("success"));
        assertEquals("该账号尚未注册", result.get("message"));
    }

    @Test
    @DisplayName("loginWithoutPassword: 已禁用账号被拒绝")
    void loginWithoutPasswordRejectsDisabledUser() {
        AdminUser user = user("alice", "ENC");
        user.setEnabled(false);
        when(verifyCodeService.validateCode("13800138000", "123456")).thenReturn(true);
        when(adminUserRepository.findByPhone("13800138000")).thenReturn(Optional.of(user));

        Map<String, Object> result = authService.loginWithoutPassword("phone", "13800138000", "123456");

        assertEquals(Boolean.FALSE, result.get("success"));
        assertEquals("账号已被禁用，请联系管理员", result.get("message"));
    }

    @Test
    @DisplayName("loginWithoutPassword: 成功返回用户名与角色")
    void loginWithoutPasswordSucceeds() {
        AdminUser user = user("alice", "ENC");
        user.setRole("ADMIN");
        when(verifyCodeService.validateCode("alice@example.com", "123456")).thenReturn(true);
        when(adminUserRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(user));

        Map<String, Object> result = authService.loginWithoutPassword("email", "alice@example.com", "123456");

        assertEquals(Boolean.TRUE, result.get("success"));
        assertEquals("alice", result.get("username"));
        assertEquals("ADMIN", result.get("role"));
    }

    // ============ 资料 / 统计 ============

    @Test
    @DisplayName("getUserProfile: 返回不含密码的 DTO")
    void getUserProfileReturnsDto() {
        AdminUser user = user("alice", "SECRET");
        user.setEmail("alice@example.com");
        user.setPhone("13800138000");
        user.setAddress("Beijing");
        user.setCreatedAt(LocalDateTime.of(2025, 1, 2, 3, 4));
        when(adminUserRepository.findByUsername("alice")).thenReturn(Optional.of(user));

        UserProfileDTO profile = authService.getUserProfile("alice");

        assertEquals(7L, profile.getId());
        assertEquals("alice", profile.getUsername());
        assertEquals("USER", profile.getRole());
        assertEquals("alice@example.com", profile.getEmail());
        assertEquals("Beijing", profile.getAddress());
        assertNotNull(profile.getCreatedAt());
    }

    @Test
    @DisplayName("getUserProfile: 用户不存在抛 IllegalArgumentException")
    void getUserProfileThrowsWhenMissing() {
        when(adminUserRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> authService.getUserProfile("ghost"));

        assertEquals("用户不存在: ghost", ex.getMessage());
    }

    @Test
    @DisplayName("getUserStatistics: 返回总数与角色分布")
    void getUserStatisticsAggregatesCounts() {
        when(adminUserRepository.count()).thenReturn(3L);
        when(adminUserRepository.countByRole())
                .thenReturn(List.<Object[]>of(new Object[]{"ADMIN", 1L}, new Object[]{"USER", 2L}));

        Map<String, Object> stats = authService.getUserStatistics();

        assertEquals(3L, stats.get("totalUsers"));
        @SuppressWarnings("unchecked")
        Map<String, Long> roles = (Map<String, Long>) stats.get("roleDistribution");
        assertEquals(1L, roles.get("ADMIN"));
        assertEquals(2L, roles.get("USER"));
    }

    @Test
    @DisplayName("updateProfile: 非法邮箱被拒绝")
    void updateProfileRejectsInvalidEmail() {
        when(adminUserRepository.findByUsername("alice")).thenReturn(Optional.of(user("alice", "ENC")));
        UpdateProfileRequest request = new UpdateProfileRequest();
        request.setEmail("bad-email");

        Map<String, Object> result = authService.updateProfile("alice", request);

        assertEquals(Boolean.FALSE, result.get("success"));
        assertEquals("邮箱格式不正确", result.get("message"));
        verify(adminUserRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    @DisplayName("updateProfile: 邮箱与他人重复被拒绝")
    void updateProfileRejectsTakenEmail() {
        AdminUser user = user("alice", "ENC");
        user.setEmail("old@example.com");
        when(adminUserRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(adminUserRepository.existsByEmail("taken@example.com")).thenReturn(true);
        UpdateProfileRequest request = new UpdateProfileRequest();
        request.setEmail("taken@example.com");

        Map<String, Object> result = authService.updateProfile("alice", request);

        assertEquals(Boolean.FALSE, result.get("success"));
        assertEquals("邮箱已被占用", result.get("message"));
    }

    @Test
    @DisplayName("updateProfile: 传空字符串清空邮箱")
    void updateProfileClearsEmailWhenBlank() {
        AdminUser user = user("alice", "ENC");
        user.setEmail("old@example.com");
        when(adminUserRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        UpdateProfileRequest request = new UpdateProfileRequest();
        request.setEmail("   ");

        Map<String, Object> result = authService.updateProfile("alice", request);

        assertEquals(Boolean.TRUE, result.get("success"));
        assertNull(user.getEmail());
        verify(adminUserRepository).save(user);
    }

    @Test
    @DisplayName("updateProfile: 成功保存并返回 profile")
    void updateProfileSucceeds() {
        AdminUser user = user("alice", "ENC");
        user.setEmail("old@example.com");
        when(adminUserRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(adminUserRepository.existsByEmail("new@example.com")).thenReturn(false);
        when(adminUserRepository.existsByPhone("13900139000")).thenReturn(false);

        UpdateProfileRequest request = new UpdateProfileRequest();
        request.setEmail(" new@example.com ");
        request.setPhone("13900139000");
        request.setAddress("  Shanghai  ");
        request.setAvatarUrl("  ");
        Map<String, Object> result = authService.updateProfile("alice", request);

        assertEquals(Boolean.TRUE, result.get("success"));
        assertEquals("信息修改成功", result.get("message"));
        assertEquals("new@example.com", user.getEmail());
        assertEquals("13900139000", user.getPhone());
        assertEquals("Shanghai", user.getAddress());
        assertNull(user.getAvatarUrl());
        UserProfileDTO profile = (UserProfileDTO) result.get("profile");
        assertEquals("new@example.com", profile.getEmail());
        verify(adminUserRepository).save(user);
    }

    @Test
    @DisplayName("adminUpdateUser: 用户不存在抛 IllegalArgumentException")
    void adminUpdateUserThrowsWhenMissing() {
        when(adminUserRepository.findById(anyLong())).thenReturn(Optional.empty());

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> authService.adminUpdateUser(404L, new UpdateProfileRequest()));

        assertTrue(ex.getMessage().contains("用户不存在"));
    }

    // ============ helpers ============

    private static AdminUser user(String username, String encodedPassword) {
        AdminUser user = new AdminUser();
        user.setId(7L);
        user.setUsername(username);
        user.setPassword(encodedPassword);
        user.setRole("USER");
        user.setEnabled(true);
        return user;
    }

    private static ChangePasswordRequest changePassword(String oldPassword, String newPassword, String confirmPassword) {
        ChangePasswordRequest request = new ChangePasswordRequest();
        request.setOldPassword(oldPassword);
        request.setNewPassword(newPassword);
        request.setConfirmPassword(confirmPassword);
        return request;
    }

    private void enableDebugMode(boolean enabled) throws Exception {
        Field field = AuthServiceImpl.class.getDeclaredField("verifyCodeDebug");
        field.setAccessible(true);
        field.setBoolean(authService, enabled);
    }
}
