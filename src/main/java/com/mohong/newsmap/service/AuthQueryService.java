package com.mohong.newsmap.service;

import com.mohong.newsmap.entity.AdminUser;
import com.mohong.newsmap.repository.AdminUserRepository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 认证域只读查询辅助：按 id/用户名/邮箱/手机号查询、用户列表与统计。
 *
 * <p>由 {@link AuthServiceImpl} 构造时装配（不注册为 Spring Bean），
 * 只包含无副作用的查询，不涉及事务边界。
 */
public class AuthQueryService {

    private final AdminUserRepository adminUserRepository;

    public AuthQueryService(AdminUserRepository adminUserRepository) {
        this.adminUserRepository = adminUserRepository;
    }

    public Optional<AdminUser> findById(Long id) {
        return adminUserRepository.findById(id);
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

    /**
     * 用户统计：总数 + 角色分布。
     */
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
}
