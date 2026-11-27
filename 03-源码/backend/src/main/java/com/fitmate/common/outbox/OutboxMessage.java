package com.fitmate.common.outbox;

import java.time.LocalDateTime;

/**
 * 本地消息表（Outbox）中的一条待投递事件。
 *
 * <p>为什么要这张表：进程在"写库成功、发消息失败"之间崩溃时，事件会永久丢失。
 * 把事件和业务数据放在**同一个本地事务**里写，再由中继器（Relay）负责投递，
 * 就把"消息不丢"变成了数据库已经能保证的事情。
 *
 * <p>字段与 `t_outbox` 一一对应；幂等键 event_id **不落库**，它由事件载荷自身携带
 * （见 {@link com.fitmate.execution.domain.SetRecordedEvent#eventId()}），
 * 消费端据此去重。
 *
 * @param eventType   事件类型，同时作路由键
 * @param payload     事件 JSON 载荷
 * @param status      NEW / SENT / FAILED
 * @param retryCount  已重试次数
 * @param nextRetryAt 下次可重试时间（指数退避）
 */
public record OutboxMessage(
        Long id,
        String eventType,
        String payload,
        OutboxStatus status,
        int retryCount,
        LocalDateTime nextRetryAt
) {

    public static OutboxMessage newPending(String eventType, String payload) {
        return new OutboxMessage(null, eventType, payload, OutboxStatus.NEW, 0, null);
    }
}