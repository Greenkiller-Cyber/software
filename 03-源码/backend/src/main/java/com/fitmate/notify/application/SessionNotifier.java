package com.fitmate.notify.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitmate.execution.domain.SessionFinishedEvent;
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
 * 会话结束 → 生成一条训练报告通知。
 *
 * <p>这是**第三个事件消费者**（前两个：日聚合、周报预留）。它验证了一件重要的事：
 * 同一个事件经过 Outbox 与路由后可以被多个消费者各自消费，彼此不影响（ADR-007）。
 *
 * <p>幂等：复用 `t_event_consume_log`，consumer 名不同即为独立的消费游标。
 * 该表挂在 stats 模块下是历史原因（第一个消费者在那儿），
 * 若再出现第四个消费者，应把它上移到 common —— 已在 ADR-007 记为待办。
 */
@Service
public class SessionNotifier {

    private static final Logger log = LoggerFactory.getLogger(SessionNotifier.class);
    private static final String CONSUMER = "session-notify";

    private final EventConsumeLogRepository consumeLogRepository;
    private final NotificationRepository notificationRepository;
    private final ObjectMapper objectMapper;

    public SessionNotifier(EventConsumeLogRepository consumeLogRepository,
                           NotificationRepository notificationRepository,
                           ObjectMapper objectMapper) {
        this.consumeLogRepository = consumeLogRepository;
        this.notificationRepository = notificationRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void onSessionFinished(SessionFinishedEvent event) {
        if (!consumeLogRepository.markConsumed(event.eventId(), CONSUMER)) {
            log.debug("重复的会话结束事件已跳过 eventId={}", event.eventId());
            return;
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("title", "训练完成");
        payload.put("message", buildMessage(event));
        payload.put("sessionId", event.sessionId());
        payload.put("durationSec", event.durationSec());

        Notification notification = new Notification(null, event.memberId(),
                NotificationType.REPORT, toJson(payload), null, "SENT", LocalDateTime.now());
        notificationRepository.save(notification);

        log.debug("已生成训练通知 member={} session={}", event.memberId(), event.sessionId());
    }

    /**
     * 文案在这里生成、而不是存进库：改措辞时历史通知会一起变好读，
     * 但代价是"当时展示过的原文"无法复原 —— 通知类内容不需要这种审计性，可以接受。
     */
    private String buildMessage(SessionFinishedEvent event) {
        Integer sec = event.durationSec();
        if (sec == null || sec <= 0) {
            return "本次训练已结束，去概览页看看今天的累计容量吧。";
        }
        int minutes = Math.max(1, sec / 60);
        return "本次训练用时约 " + minutes + " 分钟，去概览页看看今天的累计容量吧。";
    }

    private String toJson(Map<String, Object> payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            // 通知内容构造失败不应影响训练结束的主流程（会话已经结束并已提交）
            log.warn("通知载荷序列化失败，降级为纯文本", e);
            return "{\"title\":\"训练完成\",\"message\":\"本次训练已结束\"}";
        }
    }
}