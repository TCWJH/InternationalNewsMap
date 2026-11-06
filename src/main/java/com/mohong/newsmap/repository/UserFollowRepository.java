package com.mohong.newsmap.repository;

import com.mohong.newsmap.entity.UserFollow;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserFollowRepository extends JpaRepository<UserFollow, Long> {

    List<UserFollow> findByUsernameOrderByCreatedAtDesc(String username);

    Optional<UserFollow> findByIdAndUsername(Long id, String username);

    /** 幂等判断 + 并发重复订阅兜底（配合 unique 约束） */
    Optional<UserFollow> findByUsernameAndTypeAndTargetValue(String username, String type, String targetValue);

    long countByUsername(String username);
}
