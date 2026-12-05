package com.fitmate.notify.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitmate.admin.domain.AuditStatus;
import com.fitmate.admin.domain.AuditTargetType;
import com.fitmate.admin.domain.AuditTask;
import com.fitmate.admin.domain.AuditDecidedEvent;
import com.fitmate.notify.domain.Notification;
import com.fitmate.notify.domain.NotificationRepository;
import com.fitmate.notify.domain.NotificationType;
import com.fitmate.stats.domain.EventConsumeLogRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 审核结果通知的单元测试。
 *
 * <p>这条链路的价值不在"能写一条通知"，而在**重复投递不出重复消息**、
 * 以及**驳回时必须把理由带给作者** —— 否则作者只知道被拒，不知道改什么。
 */
class AuditNotifierTest {

    private FakeConsumeLog consumeLog;
    private FakeNotificationRepository notifications;
    private AuditNotifier notifier;

    @BeforeEach
    void setUp() {
        consumeLog = new FakeConsumeLog();
        notifications = new FakeNotificationRepository();
        notifier = new AuditNotifier(consumeLog, notifications, new ObjectMapper());
    }

    private AuditDecidedEvent approved() {
        AuditTask task = new AuditTask(7L, AuditTargetType.TEMPLATE, 21L, AuditStatus.APPROVED,
                1L, "内容完整", LocalDateTime.now().minusMinutes(1), LocalDateTime.now());
        return AuditDecidedEvent.of(task, 5L, "内容完整");
    }

    private AuditDecidedEvent rejected() {
        AuditTask task = new AuditTask(8L, AuditTargetType.TEMPLATE, 22L, AuditStatus.REJECTED,
                1L, "动作顺序不合理", LocalDateTime.now().minusMinutes(1), LocalDateTime.now());
        return AuditDecidedEvent.of(task, 5L, "动作顺序不合理");
    }

    private AuditDecidedEvent coachDecision(boolean approved, String comment) {
        AuditTask task = new AuditTask(9L, AuditTargetType.COACH, 5L,
                approved ? AuditStatus.APPROVED : AuditStatus.REJECTED, 1L, comment,
                LocalDateTime.now().minusMinutes(1), LocalDateTime.now());
        return AuditDecidedEvent.of(task, 5L, comment);
    }

    @Test
    @DisplayName("通过：给作者写一条 AUDIT 类型通知，标题写明通过")
    void approveWritesNotification() {
        notifier.onAuditDecided(approved());

        assertEquals(1, notifications.saved.size());
        Notification n = notifications.saved.get(0);
        assertEquals(5L, n.userId(), "通知必须发给模板作者，而不是管理员");
        assertEquals(NotificationType.AUDIT, n.type());
        assertTrue(n.payloadJson().contains("模板审核通过"));
        assertTrue(n.payloadJson().contains("\"targetId\":21"));
    }

    @Test
    @DisplayName("驳回：消息里带审核意见（作者据此知道改什么）")
    void rejectCarriesReason() {
        notifier.onAuditDecided(rejected());

        String payload = notifications.saved.get(0).payloadJson();
        assertTrue(payload.contains("模板被驳回"));
        assertTrue(payload.contains("动作顺序不合理"), "理由必须原样进消息");
    }

    @Test
    @DisplayName("教练资质通过：标题与文案都指向资质，不写「模板」")
    void coachApprovalUsesQualificationWording() {
        notifier.onAuditDecided(coachDecision(true, "材料齐全"));

        String payload = notifications.saved.get(0).payloadJson();
        assertTrue(payload.contains("教练资质审核通过"));
        assertTrue(payload.contains("可以选择你作为教练"));
        assertTrue(!payload.contains("模板 #"), "资质通知不能复用模板文案");
    }

    @Test
    @DisplayName("教练资质驳回：理由原样进消息，并提示去「我的模板」重提")
    void coachRejectionCarriesReason() {
        notifier.onAuditDecided(coachDecision(false, "证书照片不清晰"));

        String payload = notifications.saved.get(0).payloadJson();
        assertTrue(payload.contains("教练资质被驳回"));
        assertTrue(payload.contains("证书照片不清晰"));
        assertTrue(payload.contains("重新提交"));
    }

    @Test
    @DisplayName("重复投递同一事件：只写一条通知（消费日志去重）")
    void duplicateEventIsIdempotent() {
        AuditDecidedEvent event = approved();

        notifier.onAuditDecided(event);
        notifier.onAuditDecided(event);

        assertEquals(1, notifications.saved.size());
        assertEquals(1, consumeLog.consumed.size());
    }

    @Test
    @DisplayName("缺作者（模板已删）：不写通知，也不占用消费游标")
    void missingOwnerIsSkipped() {
        AuditTask task = new AuditTask(9L, AuditTargetType.TEMPLATE, 23L, AuditStatus.APPROVED,
                1L, null, LocalDateTime.now(), LocalDateTime.now());

        notifier.onAuditDecided(AuditDecidedEvent.of(task, null, null));

        assertEquals(0, notifications.saved.size());
        assertEquals(0, consumeLog.consumed.size());
    }

    // ---------------------------------------------------------------
    // 测试替身
    // ---------------------------------------------------------------

    private static class FakeConsumeLog implements EventConsumeLogRepository {

        private final Set<String> consumed = new HashSet<>();

        @Override
        public boolean markConsumed(String eventId, String consumer) {
            return consumed.add(consumer + "|" + eventId);
        }
    }

    private static class FakeNotificationRepository implements NotificationRepository {

        private final List<Notification> saved = new ArrayList<>();
        private long seq = 0;

        @Override
        public Notification save(Notification notification) {
            Notification stored = new Notification(++seq, notification.userId(), notification.type(),
                    notification.payloadJson(), notification.readAt(), notification.status(),
                    notification.createdAt());
            saved.add(stored);
            return stored;
        }

        @Override
        public Optional<Notification> findById(Long id) {
            return saved.stream().filter(n -> n.id().equals(id)).findFirst();
        }

        @Override
        public List<Notification> listByUser(Long userId, boolean unreadOnly, int limit) {
            return saved.stream().filter(n -> n.userId().equals(userId)).limit(limit).toList();
        }

        @Override
        public int countUnread(Long userId) {
            return (int) saved.stream().filter(n -> n.userId().equals(userId)).count();
        }

        @Override
        public boolean markRead(Long userId, Long id) {
            return false;
        }

        @Override
        public int markAllRead(Long userId) {
            return 0;
        }
    }
}