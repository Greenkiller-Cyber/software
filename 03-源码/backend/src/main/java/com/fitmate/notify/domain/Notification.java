package com.fitmate.notify.domain;

import java.time.LocalDateTime;

/**
 * 通知。
 *
 * <p>`payloadJson` 存结构化内容而不是拼好的字符串：展示文案会变（改措辞、加多语言），
 * 存结构则可以在读的时候重新组织；存字符串则历史通知永久锁死在旧文案上。
 *
 * @param status PENDING 待投递 / SENT 已投递 / FAILED 投递失败
 */
public record Notification(
        Long id,
        Long userId,
        NotificationType type,
        String payloadJson,
        LocalDateTime readAt,
        String status,
        LocalDateTime createdAt
) {

    public boolean isRead() {
        return readAt != null;
    }

    public Notification markRead(LocalDateTime now) {
        return isRead() ? this : new Notification(id, userId, type, payloadJson, now, status, createdAt);
    }
}