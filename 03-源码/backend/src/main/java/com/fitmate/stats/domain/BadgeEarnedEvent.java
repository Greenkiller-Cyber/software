package com.fitmate.stats.domain;

import com.fitmate.common.event.DomainEvent;

import java.time.LocalDateTime;

/**
 * 徽章已获得事件（`notify.badge.earned`）。
 *
 * <p>由 stats 模块在"结算徽章"时写入 outbox，notify 模块消费后发站内信。
 * **方向不能反过来**：notify 依赖 stats（它要读 t_event_consume_log），
 * 如果 stats 直接调 notify 的通知服务，模块间就会出现双向依赖，
 * `check-layering.py` 会直接判失败。
 *
 * <p>幂等键 `BADGE:{memberId}:{code}:v1`：同一人同一徽章只发一次通知。
 */
public record BadgeEarnedEvent(
        String eventId,
        Long memberId,
        String badgeCode,
        String badgeName,
        String conditionDesc,
        LocalDateTime earnedAt
) implements DomainEvent {

    public static final String TYPE = "notify.badge.earned";

    public static BadgeEarnedEvent of(Badge badge, Long memberId) {
        return new BadgeEarnedEvent(
                "BADGE:" + memberId + ":" + badge.code() + ":v1",
                memberId,
                badge.code(),
                badge.name(),
                badge.conditionDesc(),
                LocalDateTime.now()
        );
    }

    @Override
    public String type() {
        return TYPE;
    }
}