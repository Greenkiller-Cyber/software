package com.fitmate.common.event;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitmate.admin.domain.TemplateAuditedEvent;
import com.fitmate.execution.domain.SetRecordedEvent;
import com.fitmate.execution.domain.SessionFinishedEvent;
import com.fitmate.notify.application.AuditNotifier;
import com.fitmate.notify.application.SessionNotifier;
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
 *
 * <p>当前路由表（一个事件一个消费者，互不影响）：
 * <ul>
 *   <li>{@code stat.daily.aggregate}（组次已记录）→ 日统计聚合</li>
 *   <li>{@code notify.session.finished}（会话已结束）→ 生成训练通知</li>
 *   <li>{@code notify.audit.result}（审核已出结果）→ 给模板作者发站内信</li>
 * </ul>
 * 若将来同一事件需要多个消费者，应改为 `Map<String, List<Consumer>>`，
 * 并让每个消费者的幂等游标独立（`consume_log.consumer` 字段已支持）。
 */
@Component
public class EventRouter {

    private static final Logger log = LoggerFactory.getLogger(EventRouter.class);

    private final ObjectMapper objectMapper;
    private final DailyStatAggregator dailyStatAggregator;
    private final SessionNotifier sessionNotifier;
    private final AuditNotifier auditNotifier;

    public EventRouter(ObjectMapper objectMapper, DailyStatAggregator dailyStatAggregator,
                       SessionNotifier sessionNotifier, AuditNotifier auditNotifier) {
        this.objectMapper = objectMapper;
        this.dailyStatAggregator = dailyStatAggregator;
        this.sessionNotifier = sessionNotifier;
        this.auditNotifier = auditNotifier;
    }

    public void route(String eventType, String payload) {
        switch (eventType) {
            case SetRecordedEvent.TYPE ->
                    dailyStatAggregator.onSetRecorded(read(payload, SetRecordedEvent.class));
            case SessionFinishedEvent.TYPE ->
                    sessionNotifier.onSessionFinished(read(payload, SessionFinishedEvent.class));
            case TemplateAuditedEvent.TYPE ->
                    auditNotifier.onTemplateAudited(read(payload, TemplateAuditedEvent.class));
            default -> log.warn("未注册的事件类型 {}，已忽略", eventType);
        }
    }

    private <T> T read(String payload, Class<T> type) {
        try {
            return objectMapper.readValue(payload, type);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("事件载荷无法解析：" + payload, e);
        }
    }
}