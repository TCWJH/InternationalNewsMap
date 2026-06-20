package com.mohong.newsmap.repository;

import com.mohong.newsmap.entity.AdminUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface AdminUserRepository extends JpaRepository<AdminUser, Long> {

    Optional<AdminUser> findByUsername(String username);

    boolean existsByUsername(String username);

    Optional<AdminUser> findByEmail(String email);
    boolean existsByEmail(String email);

    Optional<AdminUser> findByPhone(String phone);
    boolean existsByPhone(String phone);

    List<AdminUser> findByRole(String role);

    @Query("SELECT u.role, COUNT(u) FROM AdminUser u GROUP BY u.role")
    List<Object[]> countByRole();

    List<AdminUser> findAllByOrderByCreatedAtDesc();
}
