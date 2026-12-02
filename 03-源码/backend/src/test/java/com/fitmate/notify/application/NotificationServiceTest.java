package com.fitmate.notify.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import com.fitmate.notify.application.dto.NotificationVO;
import com.fitmate.notify.domain.Notification;
import com.fitmate.notify.domain.NotificationRepository;
import com.fitmate.notify.domain.NotificationType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 消息中心查询与已读标记的单元测试。
 */
class NotificationServiceTest {

    private FakeRepository repository;
    private NotificationService service;

    @BeforeEach
    void setUp() {
        repository = new FakeRepository();
        repository.seed(1L, 1L, "{\"title\":\"训练完成\",\"message\":\"本次训练用时约 60 分钟\"}", null);
        repository.seed(2L, 1L, "{\"title\":\"周报已生成\",\"message\":\"上周共 3 次训练\"}", LocalDateTime.now());
        repository.seed(3L, 2L, "{\"title\":\"别人的通知\",\"message\":\"不应出现在列表里\"}", null);
        service = new NotificationService(repository, new ObjectMapper());
    }

    @Test
    @DisplayName("列表只返回自己的通知，并按未读优先排序")
    void listOnlyOwnNotifications() {
        List<NotificationVO> list = service.list(1L, false, 20);

        assertEquals(2, list.size());
        assertTrue(list.stream().noneMatch(v -> v.title().contains("别人的")));
        assertFalse(list.get(0).read(), "未读应排在前面");
    }

    @Test
    @DisplayName("unreadOnly：只返回未读")
    void listUnreadOnly() {
        List<NotificationVO> list = service.list(1L, true, 20);

        assertEquals(1, list.size());
        assertEquals("训练完成", list.get(0).title());
    }

    @Test
    @DisplayName("limit 越界被裁剪：0 → 1，1000 → 100")
    void clampsLimit() {
        assertEquals(1, service.list(1L, false, 0).size());
        assertTrue(service.list(1L, false, 1000).size() <= 100);
    }

    @Test
    @DisplayName("payload 损坏：列表仍可用，标题退化为类型名")
    void survivesBrokenPayload() {
        repository.seed(4L, 1L, "not-a-json", null);

        List<NotificationVO> list = service.list(1L, false, 20);

        NotificationVO broken = list.stream().filter(v -> v.id().equals(4L)).findFirst().orElseThrow();
        assertEquals("REPORT", broken.title());
        assertEquals("not-a-json", broken.message());
    }

    @Test
    @DisplayName("已读标记：只能标记自己的，别人的 404")
    void markReadEnforcesOwnership() {
        service.markRead(1L, 1L);
        assertEquals(0, service.unreadCount(1L), "用户 1 只有 1 条未读，标记后应为 0");

        BizException ex = assertThrows(BizException.class, () -> service.markRead(1L, 3L));
        assertEquals(ErrorCode.NOT_FOUND, ex.getErrorCode());
    }

    @Test
    @DisplayName("重复标记已读：幂等成功，不报错")
    void markReadIsIdempotent() {
        service.markRead(1L, 1L);
        service.markRead(1L, 1L);

        assertEquals(0, service.unreadCount(1L));
    }

    @Test
    @DisplayName("全部已读：返回实际更新条数")
    void markAllRead() {
        int updated = service.markAllRead(1L);

        assertEquals(1, updated);
        assertEquals(0, service.unreadCount(1L));
        assertEquals(1, service.unreadCount(2L), "不应影响其他用户");
    }

    private static class FakeRepository implements NotificationRepository {
        private final List<Notification> rows = new ArrayList<>();

        void seed(Long id, Long userId, String payload, LocalDateTime readAt) {
            rows.add(new Notification(id, userId, NotificationType.REPORT, payload, readAt, "SENT",
                    LocalDateTime.now()));
        }

        @Override
        public Notification save(Notification n) {
            rows.add(n);
            return n;
        }

        @Override
        public Optional<Notification> findById(Long id) {
            return rows.stream().filter(n -> n.id().equals(id)).findFirst();
        }

        @Override
        public List<Notification> listByUser(Long userId, boolean unreadOnly, int limit) {
            return rows.stream()
                    .filter(n -> n.userId().equals(userId))
                    .filter(n -> !unreadOnly || !n.isRead())
                    .sorted((a, b) -> Boolean.compare(a.isRead(), b.isRead()))
                    .limit(limit)
                    .toList();
        }

        @Override
        public int countUnread(Long userId) {
            return (int) rows.stream().filter(n -> n.userId().equals(userId) && !n.isRead()).count();
        }

        @Override
        public boolean markRead(Long userId, Long id) {
            for (int i = 0; i < rows.size(); i++) {
                Notification n = rows.get(i);
                if (n.id().equals(id) && n.userId().equals(userId) && !n.isRead()) {
                    rows.set(i, n.markRead(LocalDateTime.now()));
                    return true;
                }
            }
            return false;
        }

        @Override
        public int markAllRead(Long userId) {
            int count = 0;
            for (int i = 0; i < rows.size(); i++) {
                Notification n = rows.get(i);
                if (n.userId().equals(userId) && !n.isRead()) {
                    rows.set(i, n.markRead(LocalDateTime.now()));
                    count++;
                }
            }
            return count;
        }
    }
}