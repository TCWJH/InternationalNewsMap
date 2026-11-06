package com.mohong.newsmap.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * 用户关注订阅：关注一个国家 / 主题 / 事件，有新报道时可提示。
 *
 * 设计说明：
 * - username 直接存字符串而不是外键关联 admin_user——关注是轻量个人数据，
 *   用户改名/注销时按 username 清理即可，避免联表；
 * - targetValue 统一存字符串：COUNTRY 存国家代码（CN），TAG 存标签名（TECH），
 *   EVENT 存事件 id 的字符串形式，一张表覆盖三种类型；
 * - 「有新进展」的判断：lastSeenAt 之后该目标新增的报道数（实时算，不冗余存储）。
 */
@Entity
@Table(name = "user_follow",
        uniqueConstraints = @UniqueConstraint(columnNames = {"username", "follow_type", "target_value"}))
public class UserFollow {

    public static final String TYPE_COUNTRY = "COUNTRY";
    public static final String TYPE_TAG = "TAG";
    public static final String TYPE_EVENT = "EVENT";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "username", nullable = false, length = 50)
    private String username;

    @Column(name = "follow_type", nullable = false, length = 20)
    private String type;

    @Column(name = "target_value", nullable = false, length = 100)
    private String targetValue;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /** 上次查看该订阅动态的时间，之后的新报道算「未读进展」 */
    @Column(name = "last_seen_at", nullable = false)
    private LocalDateTime lastSeenAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        if (this.lastSeenAt == null) this.lastSeenAt = now;
    }

    public Long getId() { return id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getTargetValue() { return targetValue; }
    public void setTargetValue(String targetValue) { this.targetValue = targetValue; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getLastSeenAt() { return lastSeenAt; }
    public void setLastSeenAt(LocalDateTime lastSeenAt) { this.lastSeenAt = lastSeenAt; }
}
