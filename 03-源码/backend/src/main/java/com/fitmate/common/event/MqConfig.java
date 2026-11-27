package com.fitmate.common.event;

import com.fitmate.execution.domain.SetRecordedEvent;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ 拓扑声明。仅在 {@code fitmate.mq.enabled=true} 时装配。
 *
 * <p>用 durable 队列 + 持久化消息，保证 MQ 重启后事件还在；
 * 死信交换机留到有第二个消费者时再加，当前以 Outbox 表 + 重试为主。
 */
@Configuration
@EnableRabbit
@ConditionalOnProperty(name = "fitmate.mq.enabled", havingValue = "true")
public class MqConfig {

    public static final String EXCHANGE = "fitmate.event";
    public static final String STAT_QUEUE = "fitmate.stat.daily";

    @Bean
    public TopicExchange fitmateExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    public Queue fitmateStatQueue() {
        return QueueBuilder.durable(STAT_QUEUE).build();
    }

    @Bean
    public Binding fitmateStatBinding(Queue fitmateStatQueue, TopicExchange fitmateExchange) {
        return BindingBuilder.bind(fitmateStatQueue).to(fitmateExchange).with(SetRecordedEvent.TYPE);
    }
}