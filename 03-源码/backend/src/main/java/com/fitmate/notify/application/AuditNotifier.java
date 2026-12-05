package com.fitmate.notify.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitmate.admin.domain.AuditDecidedEvent;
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
 * 审核结果 → 给模板作者发一条站内信（`notify.audit.result` 的消费者）。
 *
 * <p>没有这条链路时，教练提交完只能反复刷新「我的模板」猜结果 —— 功能能跑，但体验是断的。
 * 这里的写法与 {@link SessionNotifier} 一致：先登记消费日志再写通知，重复投递直接丢弃。
 *
 * <p>**审稿意见原样带进消息**：驳回时作者最需要看的就是理由，
 * 让他去某个页面再找一次没有意义。
 */
@Service
public class AuditNotifier {

    private static final Logger log = LoggerFactory.getLogger(AuditNotifier.class);
    private static final String CONSUMER = "audit-notify";

    private final EventConsumeLogRepository consumeLogRepository;
    private final NotificationRepository notificationRepository;
    private final ObjectMapper objectMapper;

    public AuditNotifier(EventConsumeLogRepository consumeLogRepository,
                         NotificationRepository notificationRepository,
                         ObjectMapper objectMapper) {
        this.consumeLogRepository = consumeLogRepository;
        this.notificationRepository = notificationRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void onAuditDecided(AuditDecidedEvent event) {
        if (event.ownerId() == null) {
            log.warn("审核结果缺少作者 ID，跳过通知 task={}", event.taskId());
            return;
        }
        if (!consumeLogRepository.markConsumed(event.eventId(), CONSUMER)) {
            log.debug("重复的审核结果事件已跳过 eventId={}", event.eventId());
            return;
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("title", titleOf(event));
        payload.put("message", buildMessage(event));
        payload.put("targetType", event.targetType());
        payload.put("targetId", event.targetId());
        payload.put("taskId", event.taskId());
        payload.put("approved", event.approved());

        Notification notification = new Notification(null, event.ownerId(),
                NotificationType.AUDIT, toJson(payload), null, "SENT", LocalDateTime.now());
        notificationRepository.save(notification);

        log.debug("已生成审核结果通知 owner={} {}={} approved={}",
                event.ownerId(), event.targetType(), event.targetId(), event.approved());
    }

    private String titleOf(AuditDecidedEvent event) {
        if (event.isCoachQualification()) {
            return event.approved() ? "教练资质审核通过" : "教练资质被驳回";
        }
        return event.approved() ? "模板审核通过" : "模板被驳回";
    }

    private String buildMessage(AuditDecidedEvent event) {
        if (event.isCoachQualification()) {
            if (event.approved()) {
                return "你的教练资质已通过审核，会员现在可以选择你作为教练并授权查看训练数据。";
            }
            String reason = event.comment() == null || event.comment().isBlank()
                    ? "管理员未填写理由"
                    : event.comment().trim();
            return "你的教练资质被驳回：" + reason + "。补齐材料后可在「我的模板 → 教练资质」重新提交。";
        }
        if (event.approved()) {
            return "模板 #" + event.targetId() + " 已通过审核并上架，会员现在可以在生成计划时选到它。";
        }
        String reason = event.comment() == null || event.comment().isBlank()
                ? "管理员未填写理由"
                : event.comment().trim();
        return "模板 #" + event.targetId() + " 被驳回：" + reason
                + "。修改后可在「我的模板」重新提交，版本号会自动 +1。";
    }

    private String toJson(Map<String, Object> payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            log.warn("审核通知载荷序列化失败，降级为纯文本", e);
            return "{\"title\":\"审核结果\",\"message\":\"审核结果已出，请到对应页面查看\"}";
        }
    }
}