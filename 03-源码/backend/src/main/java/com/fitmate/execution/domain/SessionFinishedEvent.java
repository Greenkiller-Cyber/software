package com.fitmate.execution.domain;

import com.fitmate.common.event.DomainEvent;

import java.time.LocalDateTime;

/**
 * 训练会话已结束事件。
 *
 * <p>与 {@link SetRecordedEvent} 的区别：那个是"一组的粒度"（高频，驱动日聚合），
 * 这个是"一次训练的粒度"（频率低，驱动通知/周报/连续打卡判定）。
 * 两者分开是因为消费方关心的东西不同 —— 通知不需要知道每一组，聚合不需要知道会话边界。
 *
 * <p>幂等键带 `:finished:v1`：同一会话重复调用 finish 会产生同一个 eventId，
 * 消费者据此去重（会话结束接口本身是幂等的，事件也必须保持同一身份）。
 */
public record SessionFinishedEvent(
        String eventId,
        Long memberId,
        Long sessionId,
        Integer durationSec,
        LocalDateTime finishedAt
) implements DomainEvent {

    public static final String TYPE = "notify.session.finished";

    public static SessionFinishedEvent of(WorkoutSession session) {
        return new SessionFinishedEvent(
                "SESSION:" + session.id() + ":finished:v1",
                session.memberId(),
                session.id(),
                session.durationSec(),
                LocalDateTime.now()
        );
    }

    @Override
    public String type() {
        return TYPE;
    }
}