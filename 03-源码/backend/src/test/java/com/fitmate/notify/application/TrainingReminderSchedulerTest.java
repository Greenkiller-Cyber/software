package com.fitmate.notify.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitmate.notify.domain.Notification;
import com.fitmate.notify.domain.NotificationRepository;
import com.fitmate.notify.domain.NotificationType;
import com.fitmate.notify.domain.ReminderQueryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 训练提醒的三条规则：**只提醒没练的**、**一天只提醒一次**、**单人失败不拖垮整批**。
 */
class TrainingReminderSchedulerTest {

    private FakeReminderQueryRepository reminderQueryRepository;
    private FakeNotificationRepository notificationRepository;
    private TrainingReminderScheduler scheduler;

    private final LocalDate date = LocalDate.of(2026, 12, 3);

    @BeforeEach
    void setUp() {
        reminderQueryRepository = new FakeReminderQueryRepository();
        notificationRepository = new FakeNotificationRepository();
        scheduler = new TrainingReminderScheduler(reminderQueryRepository, notificationRepository,
                new ObjectMapper());
    }

    @Test
    @DisplayName("给今天没练的人各发一条 REMINDER")
    void remindsCandidates() {
        reminderQueryRepository.candidates = List.of(1L, 2L);

        int sent = scheduler.remindOn(date);

        assertEquals(2, sent);
        assertEquals(2, notificationRepository.saved.size());
        assertEquals(NotificationType.REMINDER, notificationRepository.saved.get(0).type());
        assertTrue(notificationRepository.saved.get(0).payloadJson().contains("今天还没练"));
    }

    @Test
    @DisplayName("当天已提醒过：跳过，不重复发")
    void skipsAlreadyReminded() {
        reminderQueryRepository.candidates = List.of(1L, 2L);
        reminderQueryRepository.reminded.add("1@" + date);

        int sent = scheduler.remindOn(date);

        assertEquals(1, sent);
        assertEquals(2L, notificationRepository.saved.get(0).userId());
    }

    @Test
    @DisplayName("没有候选：一条都不发，也不报错")
    void noCandidates() {
        int sent = scheduler.remindOn(date);

        assertEquals(0, sent);
        assertTrue(notificationRepository.saved.isEmpty());
    }

    @Test
    @DisplayName("单条写库失败：其余人照常收到")
    void singleFailureDoesNotAbortBatch() {
        reminderQueryRepository.candidates = List.of(1L, 2L);
        notificationRepository.failOnUserId = 1L;

        int sent = scheduler.remindOn(date);

        assertEquals(1, sent);
        assertEquals(1, notificationRepository.saved.size());
        assertEquals(2L, notificationRepository.saved.get(0).userId());
    }

    // ------------------------------------------------------------- 替身

    private static class FakeReminderQueryRepository implements ReminderQueryRepository {

        private List<Long> candidates = List.of();
        private final Set<String> reminded = new HashSet<>();

        @Override
        public List<Long> membersToRemind(LocalDate date) {
            return candidates;
        }

        @Override
        public boolean alreadyRemindedOn(Long memberId, LocalDate date) {
            return reminded.contains(memberId + "@" + date);
        }
    }

    private static class FakeNotificationRepository implements NotificationRepository {

        private final List<Notification> saved = new ArrayList<>();
        private Long failOnUserId;

        @Override
        public Notification save(Notification notification) {
            if (failOnUserId != null && failOnUserId.equals(notification.userId())) {
                throw new IllegalStateException("模拟写库失败");
            }
            saved.add(notification);
            return notification;
        }

        @Override
        public Optional<Notification> findById(Long id) {
            return saved.stream().filter(n -> n.id() != null && n.id().equals(id)).findFirst();
        }

        @Override
        public List<Notification> listByUser(Long userId, boolean unreadOnly, int limit) {
            return saved.stream().filter(n -> n.userId().equals(userId)).limit(limit).toList();
        }

        @Override
        public int countUnread(Long userId) {
            return 0;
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