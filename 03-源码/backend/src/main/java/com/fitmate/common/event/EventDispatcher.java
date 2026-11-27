package com.fitmate.common.event;

import com.fitmate.common.outbox.OutboxMessage;

/**
 * 事件分发器。实现分两种：
 * <ul>
 *   <li>本地模式（默认）：进程内直接路由给消费者，无需 MQ —— 单机演示用；</li>
 *   <li>RabbitMQ 模式：投递到交换机，由监听器消费。</li>
 * </ul>
 *
 * <p>两种模式共用同一套 Outbox 与幂等逻辑，因此**语义一致**，切换只改配置。
 */
public interface EventDispatcher {

    /**
     * 投递一条 Outbox 消息。抛异常表示投递失败，由中继器标记 FAILED 并重试。
     */
    void dispatch(OutboxMessage message);
}