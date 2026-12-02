package com.fitmate.notify.application.dto;

import java.time.LocalDateTime;

/**
 * 通知视图。已把 payload 里的 title / message 解析出来，前端不需要再解析 JSON。
 */
public record NotificationVO(
        Long id,
        String type,
        String title,
        String message,
        boolean read,
        LocalDateTime readAt,
        LocalDateTime createdAt
) {
}