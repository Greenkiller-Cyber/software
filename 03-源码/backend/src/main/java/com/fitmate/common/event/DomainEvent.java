package com.fitmate.common.event;

/**
 * 领域事件的最小契约。
 *
 * <p>坑位说明：事件对象本身**不依赖 MQ**，它只是"某件事发生了"的事实记录；
 * 怎么投递（进程内 / RabbitMQ）由 {@link EventDispatcher} 的实现在 infrastructure 层决定。
 * 这样领域与应用层不需要 import 任何 amqp 类型。
 */
public interface DomainEvent {

    /**
     * 幂等键，规则：{聚合类型}:{业务主键}:{版本}，如 {@code SET:12345:v1}。
     * 同一业务事实重复产生时必须返回相同值。
     */
    String eventId();

    /**
     * 事件类型，同时用作消息路由键（routing key）。
     */
    String type();
}