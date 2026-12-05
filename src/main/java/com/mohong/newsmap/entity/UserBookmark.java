package com.mohong.newsmap.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * 用户收藏的新闻：跨设备同步的个人书签。
 *
 * 设计说明：
 * - 与 UserFollow 同款思路：username 直接存字符串，newsId 存新闻 id，
 *   唯一约束 (username, news_id) 保证幂等；
 * - 前端以 localStorage 为准做本地收藏，登录后通过本表同步合并。
 */
@Entity
@Table(name = "user_bookmark",
        uniqueConstraints = @UniqueConstraint(columnNames = {"username", "news_id"}))
public class UserBookmark {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "username", nullable = false, length = 50)
    private String username;

    @Column(name = "news_id", nullable = false)
    private Long newsId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public Long getNewsId() { return newsId; }
    public void setNewsId(Long newsId) { this.newsId = newsId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
