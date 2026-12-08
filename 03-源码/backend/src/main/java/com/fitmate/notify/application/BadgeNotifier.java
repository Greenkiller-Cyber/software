package com.fitmate.notify.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitmate.notify.domain.Notification;
import com.fitmate.notify.domain.NotificationRepository;
import com.fitmate.notify.domain.NotificationType;
import com.fitmate.stats.domain.BadgeEarnedEvent;
import com.fitmate.stats.domain.EventConsumeLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 徽章获得 → 站内信。
 *
 * <p>为什么徽章要有通知：徽章是"没有反馈就等于不存在"的功能。用户不会主动去徽章页看，
 * 但一定会看消息中心。这条通知是徽章唯一的价值出口。
 *
 * <p>消费者名 `badge-notify` 独立于 `badge-award`：即使通知重试，也不会让徽章二次结算。
 */
@Service
public class BadgeNotifier {

    private static final Logger log = LoggerFactory.getLogger(BadgeNotifier.class);
    private static final String CONSUMER = "badge-notify";

    private final EventConsumeLogRepository consumeLogRepository;
    private final NotificationRepository notificationRepository;
    private final ObjectMapper objectMapper;

    public BadgeNotifier(EventConsumeLogRepository consumeLogRepository,
                         NotificationRepository notificationRepository,
                         ObjectMapper objectMapper) {
        this.consumeLogRepository = consumeLogRepository;
        this.notificationRepository = notificationRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void onBadgeEarned(BadgeEarnedEvent event) {
        if (!consumeLogRepository.markConsumed(event.eventId(), CONSUMER)) {
            log.debug("重复的徽章事件已跳过 eventId={}", event.eventId());
            return;
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("title", "获得新徽章");
        payload.put("message", buildMessage(event));
        payload.put("badgeCode", event.badgeCode());

        notificationRepository.save(new Notification(null, event.memberId(),
                NotificationType.BADGE, toJson(payload), null, "SENT", LocalDateTime.now()));

        log.debug("已生成徽章通知 member={} code={}", event.memberId(), event.badgeCode());
    }

    private String buildMessage(BadgeEarnedEvent event) {
        String condition = event.conditionDesc() == null || event.conditionDesc().isBlank()
                ? ""
                : "（" + event.conditionDesc().trim() + "）";
        return "恭喜获得「" + event.badgeName() + "」" + condition + "，去「我的徽章」看看还差哪些。";
    }

    private String toJson(Map<String, Object> payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            log.warn("徽章通知载荷序列化失败，降级为纯文本", e);
            return "{\"title\":\"获得新徽章\",\"message\":\"恭喜获得新徽章\"}";
        }
    }
}