package com.fitmate.execution.domain;

import com.fitmate.common.event.DomainEvent;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 组次已记录事件。type 与 RabbitMQ 的路由键同名。
 *
 * <p>事件只描述"发生了什么"，不描述"谁该做什么" —— 消费者增减不影响事件定义。
 */
public record SetRecordedEvent(
        String eventId,
        Long memberId,
        Long sessionId,
        Long setRecordId,
        LocalDate statDate,
        BigDecimal weightKg,
        int reps,
        LocalDateTime occurredAt
) implements DomainEvent {

    public static final String TYPE = "stat.daily.aggregate";

    public static SetRecordedEvent of(SetRecord record, WorkoutSession session, LocalDate statDate) {
        return new SetRecordedEvent(
                "SET:" + record.id() + ":v1",
                session.memberId(),
                session.id(),
                record.id(),
                statDate,
                record.weightKg(),
                record.reps(),
                LocalDateTime.now()
        );
    }

    @Override
    public String type() {
        return TYPE;
    }
}