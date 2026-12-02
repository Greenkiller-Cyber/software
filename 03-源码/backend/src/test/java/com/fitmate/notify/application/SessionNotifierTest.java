package com.fitmate.notify.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import com.fitmate.execution.domain.SessionFinishedEvent;
import com.fitmate.notify.domain.Notification;
import com.fitmate.notify.domain.NotificationRepository;
import com.fitmate.notify.domain.NotificationType;
import com.fitmate.stats.domain.EventConsumeLogRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 事件消费者（会话结束 → 训练通知）的单元测试。
 *
 * <p>重点验证两件事：**只消费一次**（幂等）与**内容是结构化的**（不是拼字符串）。
 */
class SessionNotifierTest {

    private FakeConsumeLog consumeLog;
    private FakeNotificationRepository notifications;
    private SessionNotifier notifier;

    @BeforeEach
    void setUp() {
        consumeLog = new FakeConsumeLog();
        notifications = new FakeNotificationRepository();
        notifier = new SessionNotifier(consumeLog, notifications, new ObjectMapper());
    }

    @Test
    @DisplayName("会话结束：生成一条 REPORT 通知，内容含时长")
    void createsNotification() {
        notifier.onSessionFinished(event(11L, 1L, 4125));

        assertEquals(1, notifications.saved.size());
        Notification n = notifications.saved.get(0);
        assertEquals(1L, n.userId());
        assertEquals(NotificationType.REPORT, n.type());
        assertEquals("SENT", n.status());
        assertTrue(n.payloadJson().contains("训练完成"));
        assertTrue(n.payloadJson().contains("68 分钟"), "4125 秒应进位为 68 分钟，实际：" + n.payloadJson());
        assertFalse(n.isRead(), "新通知应为未读");
    }

    @Test
    @DisplayName("同一会话重复结束：只生成一条通知（消费幂等）")
    void ignoresDuplicateEvent() {
        notifier.onSessionFinished(event(11L, 1L, 3600));
        notifier.onSessionFinished(event(11L, 1L, 3600));

        assertEquals(1, notifications.saved.size(), "eventId 相同应被消费日志拦下");
        assertEquals(1, consumeLog.consumed.size());
    }

    @Test
    @DisplayName("时长为空：仍有通知，但文案退化为通用提示")
    void handlesMissingDuration() {
        notifier.onSessionFinished(event(12L, 1L, null));

        assertEquals(1, notifications.saved.size());
        assertTrue(notifications.saved.get(0).payloadJson().contains("已结束"));
    }

    @Test
    @DisplayName("消费日志按 consumer 隔离：不同消费者的同一事件互不影响")
    void consumerCursorIsIndependent() {
        consumeLog.markConsumed("SESSION:11:finished:v1", "weekly-report");

        notifier.onSessionFinished(event(11L, 1L, 600));

        assertEquals(1, notifications.saved.size(), "别的消费者消费过，不应影响 session-notify");
    }

    private static SessionFinishedEvent event(Long sessionId, Long memberId, Integer durationSec) {
        return new SessionFinishedEvent("SESSION:" + sessionId + ":finished:v1", memberId, sessionId,
                durationSec, LocalDateTime.now());
    }

    private static class FakeConsumeLog implements EventConsumeLogRepository {
        final Set<String> consumed = new LinkedHashSet<>();

        @Override
        public boolean markConsumed(String eventId, String consumer) {
            return consumed.add(eventId + "|" + consumer);
        }
    }

    private static class FakeNotificationRepository implements NotificationRepository {
        final List<Notification> saved = new ArrayList<>();
        private long seq = 1L;

        @Override
        public Notification save(Notification n) {
            Notification persisted = new Notification(seq++, n.userId(), n.type(), n.payloadJson(),
                    n.readAt(), n.status(), LocalDateTime.now());
            saved.add(persisted);
            return persisted;
        }

        @Override
        public Optional<Notification> findById(Long id) {
            return saved.stream().filter(n -> n.id().equals(id)).findFirst();
        }

        @Override
        public List<Notification> listByUser(Long userId, boolean unreadOnly, int limit) {
            return saved.stream()
                    .filter(n -> n.userId().equals(userId))
                    .filter(n -> !unreadOnly || !n.isRead())
                    .limit(limit)
                    .toList();
        }

        @Override
        public int countUnread(Long userId) {
            return (int) saved.stream()
                    .filter(n -> n.userId().equals(userId))
                    .filter(n -> !n.isRead())
                    .count();
        }

        @Override
        public boolean markRead(Long userId, Long id) {
            for (int i = 0; i < saved.size(); i++) {
                Notification n = saved.get(i);
                if (n.id().equals(id) && n.userId().equals(userId) && !n.isRead()) {
                    saved.set(i, n.markRead(LocalDateTime.now()));
                    return true;
                }
            }
            return false;
        }

        @Override
        public int markAllRead(Long userId) {
            int count = 0;
            for (int i = 0; i < saved.size(); i++) {
                Notification n = saved.get(i);
                if (n.userId().equals(userId) && !n.isRead()) {
                    saved.set(i, n.markRead(LocalDateTime.now()));
                    count++;
                }
            }
            return count;
        }
    }
}