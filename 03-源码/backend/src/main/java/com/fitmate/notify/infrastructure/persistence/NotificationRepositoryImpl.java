package com.fitmate.notify.infrastructure.persistence;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fitmate.notify.domain.Notification;
import com.fitmate.notify.domain.NotificationRepository;
import com.fitmate.notify.domain.NotificationType;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 通知仓储实现。
 */
@Repository
public class NotificationRepositoryImpl implements NotificationRepository {

    private final NotificationMapper mapper;

    public NotificationRepositoryImpl(NotificationMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Notification save(Notification n) {
        NotificationDO d = new NotificationDO();
        d.setUserId(n.userId());
        d.setType(n.type().name());
        d.setPayloadJson(n.payloadJson());
        d.setReadAt(n.readAt());
        d.setStatus(n.status());
        mapper.insert(d);
        return new Notification(d.getId(), d.getUserId(), NotificationType.valueOf(d.getType()),
                d.getPayloadJson(), d.getReadAt(), d.getStatus(), d.getCreatedAt());
    }

    @Override
    public Optional<Notification> findById(Long id) {
        return Optional.ofNullable(mapper.selectById(id)).map(this::toDomain);
    }

    @Override
    public List<Notification> listByUser(Long userId, boolean unreadOnly, int limit) {
        var query = Wrappers.<NotificationDO>lambdaQuery()
                .eq(NotificationDO::getUserId, userId)
                .orderByAsc(NotificationDO::getReadAt)   // NULL 在前：未读优先
                .orderByDesc(NotificationDO::getCreatedAt)
                .last("LIMIT " + limit);
        if (unreadOnly) {
            query.isNull(NotificationDO::getReadAt);
        }
        return mapper.selectList(query).stream().map(this::toDomain).toList();
    }

    @Override
    public int countUnread(Long userId) {
        return Math.toIntExact(mapper.selectCount(Wrappers.<NotificationDO>lambdaQuery()
                .eq(NotificationDO::getUserId, userId)
                .isNull(NotificationDO::getReadAt)));
    }

    @Override
    public boolean markRead(Long userId, Long id) {
        return mapper.markRead(userId, id) > 0;
    }

    @Override
    public int markAllRead(Long userId) {
        return mapper.markAllRead(userId);
    }

    private Notification toDomain(NotificationDO d) {
        return new Notification(d.getId(), d.getUserId(), NotificationType.valueOf(d.getType()),
                d.getPayloadJson(), d.getReadAt(), d.getStatus(),
                d.getCreatedAt() == null ? LocalDateTime.now() : d.getCreatedAt());
    }
}