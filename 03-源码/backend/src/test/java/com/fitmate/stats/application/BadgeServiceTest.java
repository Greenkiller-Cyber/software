package com.fitmate.stats.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.fitmate.common.outbox.OutboxMessage;
import com.fitmate.common.outbox.OutboxRepository;
import com.fitmate.stats.application.dto.BadgeVO;
import com.fitmate.stats.domain.Badge;
import com.fitmate.stats.domain.BadgeGateway;
import com.fitmate.stats.domain.BadgeMetric;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 徽章结算规则：门槛、幂等、进度、连续打卡口径。
 *
 * <p>用假端口而不是 Mock：徽章逻辑的核心是"指标 → 是否授予"，值得让测试读者看到真实的数据形状。
 */
class BadgeServiceTest {

    private FakeBadgeGateway gateway;
    private FakeOutboxRepository outbox;
    private BadgeService service;

    @BeforeEach
    void setUp() {
        gateway = new FakeBadgeGateway();
        outbox = new FakeOutboxRepository();
        // 真实事件里带 LocalDateTime：不注册 JavaTimeModule 会序列化失败，
        // 徽章虽然授予了却没有事件（这条断言就是用来防这个的）
        service = new BadgeService(gateway, outbox,
                new ObjectMapper().registerModule(new JavaTimeModule()));
        gateway.badges = List.of(
                new Badge(1L, "FIRST_SESSION", "第一步", "完成第一次训练", null),
                new Badge(2L, "SESSIONS_10", "十次打卡", "累计完成 10 次训练", null),
                new Badge(3L, "TONNAGE_10T", "十吨俱乐部", "累计容量 10,000 kg", null),
                new Badge(4L, "STREAK_7", "连续七天", "连续 7 天完成训练", null),
                new Badge(5L, "MUSCLE_6", "全面覆盖", "覆盖全部 6 个肌群", null)
        );
    }

    @Test
    @DisplayName("首次训练：只拿到「第一步」，其余仍差")
    void firstSessionAwardsOnlyFirstStep() {
        gateway.metric = new BadgeMetric(1, new BigDecimal("600"), 1, 2);

        List<Badge> newly = service.awardAfterSession(1L, LocalDate.of(2026, 12, 8));

        assertEquals(1, newly.size());
        assertEquals("FIRST_SESSION", newly.get(0).code());
    }

    @Test
    @DisplayName("同一指标命中多个徽章：一次结算全发（10 吨同时满足第一步与十吨）")
    void awardsAllReachedBadges() {
        gateway.metric = new BadgeMetric(3, new BigDecimal("12000"), 3, 6);

        List<Badge> newly = service.awardAfterSession(1L, LocalDate.of(2026, 12, 8));

        List<String> codes = newly.stream().map(Badge::code).toList();
        assertTrue(codes.contains("FIRST_SESSION"));
        assertTrue(codes.contains("TONNAGE_10T"));
        assertTrue(codes.contains("MUSCLE_6"));
        assertFalse(codes.contains("SESSIONS_10"), "只有 3 次，不该发十次打卡");
    }

    @Test
    @DisplayName("已获得的徽章不再授予，也不重复发事件")
    void doesNotAwardTwice() {
        gateway.metric = new BadgeMetric(10, new BigDecimal("20000"), 7, 6);
        service.awardAfterSession(1L, LocalDate.of(2026, 12, 8));
        int eventsAfterFirst = outbox.messages.size();

        List<Badge> second = service.awardAfterSession(1L, LocalDate.of(2026, 12, 9));

        assertTrue(second.isEmpty());
        assertEquals(eventsAfterFirst, outbox.messages.size(), "第二次结算不应再产生事件");
    }

    @Test
    @DisplayName("新徽章产生一条 notify.badge.earned 事件，载荷带编码与名称")
    void publishesEventForEachNewBadge() {
        gateway.metric = new BadgeMetric(1, BigDecimal.ZERO, 1, 1);

        service.awardAfterSession(1L, LocalDate.of(2026, 12, 8));

        assertEquals(1, outbox.messages.size());
        OutboxMessage message = outbox.messages.get(0);
        assertEquals("notify.badge.earned", message.eventType());
        assertTrue(message.payload().contains("\"badgeCode\":\"FIRST_SESSION\""));
        assertTrue(message.payload().contains("\"badgeName\":\"第一步\""));
    }

    @Test
    @DisplayName("进度封顶：容量超过阈值时 current 等于 target，前端不会 >100%")
    void progressIsCapped() {
        gateway.metric = new BadgeMetric(1, new BigDecimal("99999"), 1, 1);

        List<BadgeVO> mine = service.mine(1L, LocalDate.of(2026, 12, 8));

        BadgeVO tenTon = mine.stream().filter(b -> b.code().equals("TONNAGE_10T")).findFirst().orElseThrow();
        assertEquals(0, tenTon.current().compareTo(new BigDecimal("10000")));
        assertEquals(10000, tenTon.target());
    }

    @Test
    @DisplayName("未获得的也返回，且带单位（前端要显示 3/10 次）")
    void returnsUnearnedWithUnit() {
        gateway.metric = new BadgeMetric(3, new BigDecimal("600"), 1, 2);

        List<BadgeVO> mine = service.mine(1L, LocalDate.of(2026, 12, 8));

        assertEquals(5, mine.size());
        BadgeVO sessions10 = mine.stream().filter(b -> b.code().equals("SESSIONS_10")).findFirst().orElseThrow();
        assertFalse(sessions10.earned());
        assertEquals(3, sessions10.current().intValue());
        assertEquals("次", sessions10.unit());
    }

    @Test
    @DisplayName("库里有、代码没规则：标记 ruleAvailable=false，不参与授予")
    void unknownRuleIsMarkedUnavailable() {
        gateway.badges = new ArrayList<>(gateway.badges);
        gateway.badges.add(new Badge(99L, "SUMMER_2027", "夏日限定", "活动期间完成 5 次训练", null));
        gateway.metric = new BadgeMetric(10, new BigDecimal("50000"), 7, 6);

        List<BadgeVO> mine = service.mine(1L, LocalDate.of(2026, 12, 8));
        List<Badge> newly = service.awardAfterSession(1L, LocalDate.of(2026, 12, 8));

        BadgeVO unknown = mine.stream().filter(b -> b.code().equals("SUMMER_2027")).findFirst().orElseThrow();
        assertFalse(unknown.ruleAvailable());
        assertFalse(newly.stream().anyMatch(b -> b.code().equals("SUMMER_2027")));
    }

    @Test
    @DisplayName("连续打卡：昨天练过算连续，隔一天就断")
    void streakCountsConsecutiveDaysUpToYesterday() {
        LocalDate today = LocalDate.of(2026, 12, 8);

        assertEquals(3, service.streakOf(List.of(
                today.minusDays(1), today.minusDays(2), today.minusDays(3)), today));
        assertEquals(0, service.streakOf(List.of(today.minusDays(2)), today),
                "最近一次在前天 → 已断档，连续天数归零");
        assertEquals(1, service.streakOf(List.of(today), today));
        assertEquals(0, service.streakOf(List.of(), today));
    }

    @Test
    @DisplayName("连续打卡遇到缺口即停（1、2、4 号 → 2 天）")
    void streakStopsAtGap() {
        LocalDate today = LocalDate.of(2026, 12, 8);

        assertEquals(2, service.streakOf(List.of(
                today.minusDays(1), today.minusDays(2), today.minusDays(4)), today));
    }

    @Test
    @DisplayName("连续 7 天：日期链完整才发「连续七天」")
    void awardsStreakBadgeFromDateChain() {
        LocalDate today = LocalDate.of(2026, 12, 8);
        gateway.metric = new BadgeMetric(7, new BigDecimal("5000"), 0, 3);
        for (int i = 1; i <= 7; i++) {
            gateway.dates.add(today.minusDays(i));
        }

        List<Badge> newly = service.awardAfterSession(1L, today);

        assertTrue(newly.stream().anyMatch(b -> b.code().equals("STREAK_7")),
                "7 天连续应触发「连续七天」");
    }

    @Test
    @DisplayName("连续 6 天：差一天不发")
    void doesNotAwardStreakAtSixDays() {
        LocalDate today = LocalDate.of(2026, 12, 8);
        gateway.metric = new BadgeMetric(6, new BigDecimal("5000"), 0, 3);
        for (int i = 1; i <= 6; i++) {
            gateway.dates.add(today.minusDays(i));
        }

        List<Badge> newly = service.awardAfterSession(1L, today);

        assertTrue(newly.stream().noneMatch(b -> b.code().equals("STREAK_7")));
    }

    /** 假端口：指标和已获得集合都可编程，便于把规则边界写清楚。 */
    private static class FakeBadgeGateway implements BadgeGateway {

        private List<Badge> badges = new ArrayList<>();
        private BadgeMetric metric = BadgeMetric.empty();
        private final Map<String, LocalDateTime> earned = new HashMap<>();
        private final List<LocalDate> dates = new ArrayList<>();

        @Override
        public List<Badge> all() {
            return badges;
        }

        @Override
        public Map<String, LocalDateTime> earnedOf(Long memberId) {
            return new LinkedHashMap<>(earned);
        }

        @Override
        public boolean award(Long memberId, Long badgeId) {
            String code = badges.stream().filter(b -> b.id().equals(badgeId))
                    .map(Badge::code).findFirst().orElseThrow();
            if (earned.containsKey(code)) {
                return false;
            }
            earned.put(code, LocalDateTime.now());
            return true;
        }

        @Override
        public BadgeMetric metricOf(Long memberId) {
            return new BadgeMetric(metric.sessions(), metric.tonnage(), 0, metric.muscleGroups());
        }

        @Override
        public List<LocalDate> recentStatDates(Long memberId, int limit) {
            return dates.stream().sorted(Comparator.reverseOrder()).limit(limit).toList();
        }
    }

    private static class FakeOutboxRepository implements OutboxRepository {

        private final List<OutboxMessage> messages = new ArrayList<>();

        @Override
        public void save(OutboxMessage message) {
            messages.add(message);
        }

        @Override
        public List<OutboxMessage> findPending(int limit) {
            return List.of();
        }

        @Override
        public void markSent(Long id) {
        }

        @Override
        public void markFailed(Long id, String reason) {
        }
    }
}