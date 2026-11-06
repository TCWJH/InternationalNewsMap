package com.mohong.newsmap.service;

import com.mohong.newsmap.dto.FollowDTO;
import com.mohong.newsmap.entity.Country;
import com.mohong.newsmap.entity.NewsEvent;
import com.mohong.newsmap.entity.UserFollow;
import com.mohong.newsmap.repository.CountryRepository;
import com.mohong.newsmap.repository.NewsEventRepository;
import com.mohong.newsmap.repository.NewsItemRepository;
import com.mohong.newsmap.repository.UserFollowRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

/**
 * 关注订阅：关注国家 / 主题 / 事件，有新报道时提示。
 *
 * 「新进展」判定：publishedAt > lastSeenAt 的活跃报道数，实时查询不冗余存储。
 * lastSeenAt 在用户「查看该订阅动态」时推进（前端打开订阅面板或点进某条订阅）。
 *
 * 上限：每人最多 30 条订阅，防止滥用；类型和目标值在创建时校验存在性。
 */
@Service
public class FollowService {

    private static final Logger log = LoggerFactory.getLogger(FollowService.class);

    /** 每人订阅上限 */
    private static final int MAX_FOLLOWS = 30;
    /** 每条订阅返回的未读报道 id 上限（新→旧） */
    private static final int NEWS_ID_LIMIT = 20;

    /** 与 published_at 写入口径（NewsFetchService/Briefing/Weekly）保持一致，避免时区漂移 */
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    private static final Set<String> VALID_TYPES = Set.of(
            UserFollow.TYPE_COUNTRY, UserFollow.TYPE_TAG, UserFollow.TYPE_EVENT);

    private static final Map<String, String> TAG_LABELS = Map.ofEntries(
            Map.entry("TECH", "科技"), Map.entry("ECONOMY", "经济"), Map.entry("ENERGY", "能源"),
            Map.entry("POLITICS", "政治"), Map.entry("HEALTH", "卫生"), Map.entry("DEFENSE", "防务"),
            Map.entry("DISASTER", "灾害"), Map.entry("JUSTICE", "司法"),
            Map.entry("SPORTS", "体育"), Map.entry("ENTERTAINMENT", "娱乐"), Map.entry("GENERAL", "综合"));

    private final UserFollowRepository followRepository;
    private final NewsItemRepository newsItemRepository;
    private final CountryRepository countryRepository;
    private final NewsEventRepository eventRepository;

    public FollowService(UserFollowRepository followRepository,
                         NewsItemRepository newsItemRepository,
                         CountryRepository countryRepository,
                         NewsEventRepository eventRepository) {
        this.followRepository = followRepository;
        this.newsItemRepository = newsItemRepository;
        this.countryRepository = countryRepository;
        this.eventRepository = eventRepository;
    }

    /** 当前用户的订阅列表（含未读进展数与报道 id） */
    @Transactional(readOnly = true)
    public List<FollowDTO> list(String username) {
        List<FollowDTO> result = new ArrayList<>();
        for (UserFollow follow : followRepository.findByUsernameOrderByCreatedAtDesc(username)) {
            result.add(toDTO(follow));
        }
        return result;
    }

    /**
     * 新增订阅；重复订阅幂等返回已有条目。
     * 注意：刻意不加 @Transactional——若包在共享事务里，saveAndFlush 的
     * DataIntegrityViolationException 会把外层事务标记 rollback-only，
     * catch 后的提交会炸 UnexpectedRollbackException；各仓库方法自带事务即可。
     */
    public FollowDTO add(String username, String type, String targetValue) {
        if (type == null || !VALID_TYPES.contains(type)) {
            throw new IllegalArgumentException("不支持的订阅类型: " + type);
        }
        if (targetValue == null || targetValue.isBlank()) {
            throw new IllegalArgumentException("订阅目标不能为空");
        }
        final String target = targetValue.trim();

        // 校验目标存在（同时拿到展示名）
        String label = resolveLabel(type, target);
        if (label == null) {
            throw new IllegalArgumentException("订阅目标不存在: " + targetValue);
        }

        Optional<UserFollow> existing = followRepository
                .findByUsernameAndTypeAndTargetValue(username, type, target);
        if (existing.isPresent()) {
            return toDTO(existing.get());
        }

        if (followRepository.countByUsername(username) >= MAX_FOLLOWS) {
            throw new IllegalStateException("最多关注 " + MAX_FOLLOWS + " 个目标");
        }

        UserFollow follow = new UserFollow();
        follow.setUsername(username);
        follow.setType(type);
        follow.setTargetValue(target);
        follow.setLastSeenAt(LocalDateTime.now(ZONE));
        try {
            followRepository.saveAndFlush(follow);
        } catch (DataIntegrityViolationException e) {
            // 并发重复订阅：unique 约束兜底，回查库返回真实持久化条目（带 id）
            log.info("FOLLOW: 并发重复订阅 {}={}，返回已有条目", username, target);
            UserFollow existing2 = followRepository
                    .findByUsernameAndTypeAndTargetValue(username, type, target)
                    .orElse(follow);
            return toDTO(existing2);
        }
        log.info("FOLLOW: 用户 {} 订阅 {}={}", username, type, target);
        return toDTO(follow);
    }

    /** 取消订阅 */
    @Transactional
    public boolean remove(String username, Long id) {
        Optional<UserFollow> follow = followRepository.findByIdAndUsername(id, username);
        if (follow.isPresent()) {
            followRepository.delete(follow.get());
            return true;
        }
        return false;
    }

    /** 推进 lastSeenAt（查看动态后调用），返回是否命中本人订阅 */
    @Transactional
    public boolean markSeen(String username, Long id) {
        return followRepository.findByIdAndUsername(id, username).map(f -> {
            f.setLastSeenAt(LocalDateTime.now(ZONE));
            followRepository.save(f);
            return true;
        }).orElse(false);
    }

    /** 查看全部动态：所有订阅的 lastSeenAt 一并推进 */
    @Transactional
    public void markAllSeen(String username) {
        LocalDateTime now = LocalDateTime.now(ZONE);
        for (UserFollow follow : followRepository.findByUsernameOrderByCreatedAtDesc(username)) {
            follow.setLastSeenAt(now);
        }
    }

    // ==================== 私有方法 ====================

    private FollowDTO toDTO(UserFollow follow) {
        FollowDTO dto = new FollowDTO();
        dto.setId(follow.getId());
        dto.setType(follow.getType());
        dto.setTargetValue(follow.getTargetValue());
        dto.setCreatedAt(follow.getCreatedAt());
        dto.setLastSeenAt(follow.getLastSeenAt());
        dto.setLabel(resolveLabel(follow.getType(), follow.getTargetValue()));

        LocalDateTime after = follow.getLastSeenAt();
        long newCount = 0;
        List<Long> newsIds = List.of();
        switch (follow.getType()) {
            case UserFollow.TYPE_COUNTRY -> {
                newCount = newsItemRepository.countActiveByCountryAfter(follow.getTargetValue(), after);
                newsIds = newsItemRepository.findActiveByCountryCode(follow.getTargetValue()).stream()
                        .filter(n -> n.getPublishedAt() != null && n.getPublishedAt().isAfter(after))
                        .sorted(Comparator.comparing((com.mohong.newsmap.entity.NewsItem n) -> n.getPublishedAt()).reversed())
                        .limit(NEWS_ID_LIMIT)
                        .map(com.mohong.newsmap.entity.NewsItem::getId)
                        .toList();
            }
            case UserFollow.TYPE_TAG -> {
                newCount = newsItemRepository.countActiveByTagAfter(follow.getTargetValue(), after);
                newsIds = newsItemRepository.findActiveByTagAfter(follow.getTargetValue(), after,
                        org.springframework.data.domain.PageRequest.of(0, NEWS_ID_LIMIT));
            }
            case UserFollow.TYPE_EVENT -> {
                // 脏数据防护：targetValue 非数字时跳过计数而不是让整个列表 500
                Long eventId = null;
                try {
                    eventId = Long.valueOf(follow.getTargetValue());
                } catch (NumberFormatException ignored) {
                }
                if (eventId == null) break;
                newCount = newsItemRepository.countActiveByEventAfter(eventId, after);
                newsIds = newsItemRepository.findActiveByEventId(eventId).stream()
                        .filter(n -> n.getPublishedAt() != null && n.getPublishedAt().isAfter(after))
                        .sorted(Comparator.comparing((com.mohong.newsmap.entity.NewsItem n) -> n.getPublishedAt()).reversed())
                        .limit(NEWS_ID_LIMIT)
                        .map(com.mohong.newsmap.entity.NewsItem::getId)
                        .toList();
            }
            default -> log.warn("FOLLOW: 未知订阅类型 {}", follow.getType());
        }
        dto.setNewCount(newCount);
        dto.setNewsIds(newsIds);
        return dto;
    }

    /** 解析展示名；目标不存在返回 null */
    private String resolveLabel(String type, String targetValue) {
        return switch (type) {
            case UserFollow.TYPE_COUNTRY -> countryRepository.findByCode(targetValue)
                    .map(Country::getNameCn).orElse(null);
            case UserFollow.TYPE_TAG -> TAG_LABELS.containsKey(targetValue)
                    ? TAG_LABELS.get(targetValue) : null;
            case UserFollow.TYPE_EVENT -> {
                try {
                    yield eventRepository.findById(Long.valueOf(targetValue))
                            .map(NewsEvent::getLatestTitle).orElse(null);
                } catch (NumberFormatException e) {
                    yield null;
                }
            }
            default -> null;
        };
    }
}
