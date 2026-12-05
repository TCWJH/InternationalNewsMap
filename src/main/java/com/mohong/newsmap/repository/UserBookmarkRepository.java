package com.mohong.newsmap.repository;

import com.mohong.newsmap.entity.UserBookmark;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserBookmarkRepository extends JpaRepository<UserBookmark, Long> {

    List<UserBookmark> findByUsernameOrderByCreatedAtDesc(String username);

    Optional<UserBookmark> findByUsernameAndNewsId(String username, Long newsId);

    void deleteByUsernameAndNewsId(String username, Long newsId);

    long countByUsername(String username);
}
