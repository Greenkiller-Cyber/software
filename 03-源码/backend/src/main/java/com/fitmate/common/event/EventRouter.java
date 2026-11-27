package com.fitmate.common.event;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitmate.execution.domain.SetRecordedEvent;
import com.fitmate.stats.application.DailyStatAggregator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 事件路由器：事件类型 → 消费者。
 *
 * <p>本地模式与 RabbitMQ 模式共用本类，因此两种投递方式的**业务语义完全一致**。
 * 未注册的类型只记警告不抛错 —— 新事件先上线、消费者后上线是正常演进，
 * 不该让中继器因此阻塞。
 */
@Component
public class EventRouter {

    private static final Logger log = LoggerFactory.getLogger(EventRouter.class);

    private final ObjectMapper objectMapper;
    private final DailyStatAggregator dailyStatAggregator;

    public EventRouter(ObjectMapper objectMapper, DailyStatAggregator dailyStatAggregator) {
        this.objectMapper = objectMapper;
        this.dailyStatAggregator = dailyStatAggregator;
    }

    public void route(String eventType, String payload) {
        switch (eventType) {
            case SetRecordedEvent.TYPE -> dailyStatAggregator.onSetRecorded(read(payload));
            default -> log.warn("未注册的事件类型 {}，已忽略", eventType);
        }
    }

    private SetRecordedEvent read(String payload) {
        try {
            return objectMapper.readValue(payload, SetRecordedEvent.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("事件载荷无法解析：" + payload, e);
        }
    }
}