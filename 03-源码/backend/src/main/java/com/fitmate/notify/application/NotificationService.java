package com.fitmate.notify.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import com.fitmate.notify.application.dto.NotificationVO;
import com.fitmate.notify.domain.Notification;
import com.fitmate.notify.domain.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 消息中心：列表、未读数、已读标记。
 *
 * <p>所有方法都带 userId 条件：越权在这里不是"先查再判断"，而是**查询条件本身就不给机会** ——
 * `markRead(userId, id)` 的 SQL 带 `user_id = ?`，别人的通知更新不到，返回 false → 404。
 */
@Service
public class NotificationService {

    private static final int MAX_LIMIT = 100;
    private static final int DEFAULT_LIMIT = 20;

    private final NotificationRepository repository;
    private final ObjectMapper objectMapper;

    public NotificationService(NotificationRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public List<NotificationVO> list(Long userId, Boolean unreadOnly, Integer limit) {
        int size = limit == null ? DEFAULT_LIMIT : Math.min(Math.max(limit, 1), MAX_LIMIT);
        return repository.listByUser(userId, Boolean.TRUE.equals(unreadOnly), size).stream()
                .map(this::toVO)
                .toList();
    }

    @Transactional(readOnly = true)
    public int unreadCount(Long userId) {
        return repository.countUnread(userId);
    }

    /**
     * 标记单条已读。重复标记返回成功（幂等），不存在或非本人返回 404。
     */
    @Transactional
    public void markRead(Long userId, Long notificationId) {
        boolean updated = repository.markRead(userId, notificationId);
        if (!updated) {
            // 已读的通知不会被再更新一次，但"已是已读"对调用方仍是成功语义
            if (repository.findById(notificationId).filter(n -> n.userId().equals(userId)).isPresent()) {
                return;
            }
            throw new BizException(ErrorCode.NOT_FOUND, "通知不存在");
        }
    }

    @Transactional
    public int markAllRead(Long userId) {
        return repository.markAllRead(userId);
    }

    private NotificationVO toVO(Notification n) {
        String title = null;
        String message = null;
        if (n.payloadJson() != null && !n.payloadJson().isBlank()) {
            try {
                JsonNode node = objectMapper.readTree(n.payloadJson());
                title = node.path("title").asText(null);
                message = node.path("message").asText(null);
            } catch (Exception e) {
                // 载荷损坏不影响列表可用：标题退化为类型名
                message = n.payloadJson();
            }
        }
        return new NotificationVO(n.id(), n.type().name(),
                title == null ? n.type().name() : title,
                message, n.isRead(), n.readAt(), n.createdAt());
    }
}