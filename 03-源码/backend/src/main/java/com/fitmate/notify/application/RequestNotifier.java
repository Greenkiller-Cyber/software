package com.fitmate.notify.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitmate.notify.domain.Notification;
import com.fitmate.notify.domain.NotificationRepository;
import com.fitmate.notify.domain.NotificationType;
import com.fitmate.stats.domain.EventConsumeLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 申请流转 → 站内信（FR-20）。
 *
 * <p>与本模块其它消费者不同：这里的事件是**通用的一对一通知**（载荷里带 `userId`），
 * 一次接单、一次完成各发一条，收件人分别是学员和教练。共用同一个消费者名 `request-notify`，
 * 幂等仍然按 `(eventId, consumer)` 去重 —— 事件本身是独立的事务产物，不会互相顶掉。
 *
 * <p>为什么不做成两个事件类型：事件类型区分的是"语义"，而这两个的语义完全一样（"告诉某个人一件事"）。
 * 用一个通用事件能让以后新增的通知场景（比如计划调整建议）不用再加路由。
 */
@Service
public class RequestNotifier {

    private static final Logger log = LoggerFactory.getLogger(RequestNotifier.class);

    private static final String CONSUMER = "request-notify";

    private final EventConsumeLogRepository consumeLogRepository;
    private final NotificationRepository notificationRepository;
    private final ObjectMapper objectMapper;

    public RequestNotifier(EventConsumeLogRepository consumeLogRepository,
                           NotificationRepository notificationRepository,
                           ObjectMapper objectMapper) {
        this.consumeLogRepository = consumeLogRepository;
        this.notificationRepository = notificationRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void onRequestChanged(String eventId, String payload) {
        JsonNode node;
        try {
            node = objectMapper.readTree(payload);
        } catch (Exception e) {
            log.warn("申请通知载荷无法解析，已丢弃 payload={}", payload);
            return;
        }
        if (!consumeLogRepository.markConsumed(eventId, CONSUMER)) {
            log.debug("重复的申请通知事件已跳过 eventId={}", eventId);
            return;
        }
        long userId = node.path("userId").asLong();
        if (userId <= 0) {
            log.warn("申请通知缺少收件人，已跳过 eventId={}", eventId);
            return;
        }
        notificationRepository.save(new Notification(null, userId, NotificationType.REQUEST,
                payload, null, "SENT", LocalDateTime.now()));
        log.debug("已生成申请通知 userId={} requestId={}", userId, node.path("requestId").asLong());
    }
}