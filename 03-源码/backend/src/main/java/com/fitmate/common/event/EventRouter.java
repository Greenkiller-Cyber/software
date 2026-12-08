package com.fitmate.common.event;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitmate.admin.domain.AuditDecidedEvent;
import com.fitmate.execution.domain.SetRecordedEvent;
import com.fitmate.execution.domain.SessionFinishedEvent;
import com.fitmate.coach.domain.CommentAddedEvent;
import com.fitmate.notify.application.AuditNotifier;
import com.fitmate.notify.application.BadgeNotifier;
import com.fitmate.notify.application.CommentNotifier;
import com.fitmate.notify.application.RequestNotifier;
import com.fitmate.notify.application.SessionNotifier;
import com.fitmate.stats.application.BadgeAwarder;
import com.fitmate.stats.application.DailyStatAggregator;
import com.fitmate.stats.domain.BadgeEarnedEvent;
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
 * <p>当前路由表：
 * <ul>
 *   <li>{@code stat.daily.aggregate}（组次已记录）→ 日统计聚合</li>
 *   <li>{@code notify.session.finished}（会话已结束）→ ① 训练通知 ② 徽章结算（两个消费者）</li>
 *   <li>{@code notify.audit.result}（审核已出结果）→ 给模板作者 / 教练本人发站内信</li>
 *   <li>{@code notify.badge.earned}（徽章已获得）→ 发徽章站内信</li>
 *   <li>{@code notify.coach.comment}（教练已点评）→ 给学员发点评站内信</li>
 * </ul>
 *
 * <p>同一事件挂多个消费者时，在 case 里按顺序调用。**它们必须彼此独立**：
 * 各自用不同的 `consume_log.consumer` 游标，一个失败不能影响另一个的幂等。
 * 顺序不敏感（都只读事件、只写自己的表），因此不需要引入 `Map<String, List<Consumer>>`；
 * 真出现"消费者之间有顺序要求"时再重构，现在重构只是把 switch 换成更绕的 switch。
 */
@Component
public class EventRouter {

    private static final Logger log = LoggerFactory.getLogger(EventRouter.class);

    private final ObjectMapper objectMapper;
    private final DailyStatAggregator dailyStatAggregator;
    private final SessionNotifier sessionNotifier;
    private final AuditNotifier auditNotifier;
    private final BadgeAwarder badgeAwarder;
    private final BadgeNotifier badgeNotifier;
    private final CommentNotifier commentNotifier;
    private final RequestNotifier requestNotifier;

    public EventRouter(ObjectMapper objectMapper, DailyStatAggregator dailyStatAggregator,
                       SessionNotifier sessionNotifier, AuditNotifier auditNotifier,
                       BadgeAwarder badgeAwarder, BadgeNotifier badgeNotifier,
                       CommentNotifier commentNotifier, RequestNotifier requestNotifier) {
        this.objectMapper = objectMapper;
        this.dailyStatAggregator = dailyStatAggregator;
        this.sessionNotifier = sessionNotifier;
        this.auditNotifier = auditNotifier;
        this.badgeAwarder = badgeAwarder;
        this.badgeNotifier = badgeNotifier;
        this.commentNotifier = commentNotifier;
        this.requestNotifier = requestNotifier;
    }

    public void route(String eventType, String payload) {
        switch (eventType) {
            case SetRecordedEvent.TYPE ->
                    dailyStatAggregator.onSetRecorded(read(payload, SetRecordedEvent.class));
            case SessionFinishedEvent.TYPE -> {
                // 两个消费者：训练通知、徽章结算。各自幂等，顺序无关
                SessionFinishedEvent event = read(payload, SessionFinishedEvent.class);
                sessionNotifier.onSessionFinished(event);
                badgeAwarder.onSessionFinished(event);
            }
            case AuditDecidedEvent.TYPE ->
                    auditNotifier.onAuditDecided(read(payload, AuditDecidedEvent.class));
            // 通用的一对一通知：载荷里带 userId，用于带训/答疑申请的接单与完成（FR-20）
            case "notify.coach.request" -> requestNotifier.onRequestChanged(eventIdOf(payload), payload);
            case BadgeEarnedEvent.TYPE ->
                    badgeNotifier.onBadgeEarned(read(payload, BadgeEarnedEvent.class));
            case CommentAddedEvent.TYPE ->
                    commentNotifier.onCommentAdded(read(payload, CommentAddedEvent.class));
            default -> log.warn("未注册的事件类型 {}，已忽略", eventType);
        }
    }

    /**
     * 从载荷里取事件 ID：一对一通知类事件（如 `notify.coach.request`）没有独立的领域事件类，
     * 事件 ID 由生产者在载荷里生成。缺失时退化为载荷哈希 —— 至少能挡住"同一载荷重复消费"。
     */
    private String eventIdOf(String payload) {
        try {
            String id = objectMapper.readTree(payload).path("eventId").asText(null);
            if (id != null && !id.isBlank()) {
                return id;
            }
        } catch (Exception e) {
            log.warn("事件 ID 解析失败，降级为载荷哈希", e);
        }
        return Integer.toHexString(payload.hashCode());
    }

    private <T> T read(String payload, Class<T> type) {
        try {
            return objectMapper.readValue(payload, type);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("事件载荷无法解析：" + payload, e);
        }
    }
}