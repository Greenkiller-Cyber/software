package com.fitmate.notify.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitmate.notify.domain.Notification;
import com.fitmate.notify.domain.NotificationRepository;
import com.fitmate.notify.domain.NotificationType;
import com.fitmate.stats.domain.Badge;
import com.fitmate.stats.domain.BadgeEarnedEvent;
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

class BadgeNotifierTest {

    private FakeConsumeLog consumeLog;
    private FakeNotificationRepository notifications;
    private BadgeNotifier notifier;

    @BeforeEach
    void setUp() {
        consumeLog = new FakeConsumeLog();
        notifications = new FakeNotificationRepository();
        notifier = new BadgeNotifier(consumeLog, notifications, new ObjectMapper());
    }

    private BadgeEarnedEvent event() {
        return BadgeEarnedEvent.of(new Badge(3L, "TONNAGE_10T", "十吨俱乐部",
                "累计训练容量达到 10,000 kg", null), 5L);
    }

    @Test
    @DisplayName("发一条 BADGE 类型通知，正文带徽章名与条件")
    void writesBadgeNotification() {
        notifier.onBadgeEarned(event());

        assertEquals(1, notifications.saved.size());
        Notification n = notifications.saved.get(0);
        assertEquals(5L, n.userId());
        assertEquals(NotificationType.BADGE, n.type());
        assertTrue(n.payloadJson().contains("获得新徽章"));
        assertTrue(n.payloadJson().contains("十吨俱乐部"));
        assertTrue(n.payloadJson().contains("10,000 kg"));
    }

    @Test
    @DisplayName("同一事件重复投递：只写一条（消费日志去重）")
    void deduplicatesByEventId() {
        notifier.onBadgeEarned(event());
        notifier.onBadgeEarned(event());

        assertEquals(1, notifications.saved.size());
        assertEquals(1, consumeLog.consumed.size());
    }

    @Test
    @DisplayName("事件缺条件描述：文案不留空括号")
    void handlesBlankCondition() {
        notifier.onBadgeEarned(BadgeEarnedEvent.of(
                new Badge(9L, "MYSTERY", "神秘徽章", null, null), 5L));

        String payload = notifications.saved.get(0).payloadJson();
        assertTrue(payload.contains("神秘徽章"));
        assertTrue(!payload.contains("（）"), "条件为空时不能出现空括号");
    }

    private static class FakeConsumeLog implements EventConsumeLogRepository {

        private final Set<String> consumed = new HashSet<>();

        @Override
        public boolean markConsumed(String eventId, String consumer) {
            return consumed.add(eventId + ":" + consumer);
        }
    }

    private static class FakeNotificationRepository implements NotificationRepository {

        private final List<Notification> saved = new ArrayList<>();

        @Override
        public Notification save(Notification notification) {
            saved.add(notification);
            return notification;
        }

        @Override
        public Optional<Notification> findById(Long id) {
            return Optional.empty();
        }

        @Override
        public List<Notification> listByUser(Long userId, boolean unreadOnly, int limit) {
            return saved;
        }

        @Override
        public int countUnread(Long userId) {
            return saved.size();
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