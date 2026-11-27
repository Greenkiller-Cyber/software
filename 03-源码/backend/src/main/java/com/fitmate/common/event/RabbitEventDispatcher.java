package com.fitmate.common.event;

import com.fitmate.common.outbox.OutboxMessage;
import org.springframework.amqp.core.AmqpTemplate;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

/**
 * RabbitMQ 分发器：投递到 topic 交换机，由监听器消费。
 *
 * <p>仅当 {@code fitmate.mq.enabled=true} 且 MQ 可用时生效；否则容器内也会回落到本地分发器。
 * 投递失败会抛异常，由 OutboxRelay 标记重试 —— 这里不做本地重试，避免与中继器重复重试。
 */
@Component
@ConditionalOnProperty(name = "fitmate.mq.enabled", havingValue = "true")
public class RabbitEventDispatcher implements EventDispatcher {

    private final AmqpTemplate amqpTemplate;
    private final EventRouter eventRouter;

    public RabbitEventDispatcher(AmqpTemplate amqpTemplate, EventRouter eventRouter) {
        this.amqpTemplate = amqpTemplate;
        this.eventRouter = eventRouter;
    }

    @Override
    public void dispatch(OutboxMessage message) {
        amqpTemplate.convertAndSend(MqConfig.EXCHANGE, message.eventType(), message.payload());
    }

    /**
     * 消费入口。路由键决定交给哪个消费者，因此监听器只做"转发给路由器"。
     */
    @RabbitListener(queues = MqConfig.STAT_QUEUE)
    public void onStatEvent(String payload,
                            @Header(AmqpHeaders.RECEIVED_ROUTING_KEY) String routingKey) {
        eventRouter.route(routingKey, payload);
    }
}