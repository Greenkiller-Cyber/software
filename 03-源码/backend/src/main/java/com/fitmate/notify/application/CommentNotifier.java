package com.fitmate.notify.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitmate.coach.domain.CommentAddedEvent;
import com.fitmate.notify.domain.Notification;
import com.fitmate.notify.domain.NotificationRepository;
import com.fitmate.notify.domain.NotificationType;
import com.fitmate.stats.domain.EventConsumeLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 教练点评 → 站内信。
 *
 * <p>为什么点评一定要通知：点评是**教练主动给的东西**，学员不会每分钟去刷页面，
 * 不通知就等于没写。这也是"教练服务"这个模块对学员唯一有感知的出口。
 *
 * <p>消费者名 `comment-notify` 与 `session-notify` / `badge-notify` 并列，
 * 各自独立幂等游标：点评通知重试不会影响训练报告。
 */
@Service
public class CommentNotifier {

    private static final Logger log = LoggerFactory.getLogger(CommentNotifier.class);

    private static final String CONSUMER = "comment-notify";

    /** 站内信里放点评摘要，太长会在消息中心里把列表撑开。 */
    private static final int EXCERPT_CHARS = 60;

    private final EventConsumeLogRepository consumeLogRepository;
    private final NotificationRepository notificationRepository;
    private final ObjectMapper objectMapper;

    public CommentNotifier(EventConsumeLogRepository consumeLogRepository,
                           NotificationRepository notificationRepository,
                           ObjectMapper objectMapper) {
        this.consumeLogRepository = consumeLogRepository;
        this.notificationRepository = notificationRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void onCommentAdded(CommentAddedEvent event) {
        if (!consumeLogRepository.markConsumed(event.eventId(), CONSUMER)) {
            log.debug("重复的点评事件已跳过 eventId={}", event.eventId());
            return;
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("title", "收到教练点评");
        payload.put("message", buildMessage(event));
        payload.put("coachName", event.coachName());
        payload.put("targetType", event.targetType());
        payload.put("targetId", event.targetId());
        payload.put("rating", event.rating());

        notificationRepository.save(new Notification(null, event.memberId(),
                NotificationType.COMMENT, toJson(payload), null, "SENT", LocalDateTime.now()));

        log.debug("已生成点评通知 member={} commentId={}", event.memberId(), event.commentId());
    }

    private String buildMessage(CommentAddedEvent event) {
        String target = "PLAN".equals(event.targetType()) ? "训练计划" : "这次训练";
        String rating = event.rating() == null ? "" : "（评分 " + event.rating() + "/5）";
        return event.coachName() + "点评了你的" + target + rating + "：" + excerpt(event.content());
    }

    private String excerpt(String content) {
        if (content == null) {
            return "";
        }
        return content.length() <= EXCERPT_CHARS ? content : content.substring(0, EXCERPT_CHARS) + "…";
    }

    private String toJson(Map<String, Object> payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            log.warn("点评通知载荷序列化失败，降级为纯文本", e);
            return "{\"title\":\"收到教练点评\",\"message\":\"教练点评了你的训练\"}";
        }
    }
}