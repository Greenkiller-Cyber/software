package com.fitmate.stats.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitmate.common.outbox.OutboxMessage;
import com.fitmate.common.outbox.OutboxRepository;
import com.fitmate.stats.application.dto.BadgeVO;
import com.fitmate.stats.domain.Badge;
import com.fitmate.stats.domain.BadgeEarnedEvent;
import com.fitmate.stats.domain.BadgeGateway;
import com.fitmate.stats.domain.BadgeMetric;
import com.fitmate.stats.domain.BadgeRule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 徽章结算与查询（FR-27）。
 *
 * <p>触发时机：一次训练**结束之后**（`notify.session.finished` 事件）。
 * 不在"记录一组"时判定 —— 那会把 6 条规则的判定摊到每一组上，既浪费又会让
 * "训练中途已经拿到 10 吨徽章"这种语义变得可疑。训练结束才是自然的结算点。
 *
 * <p>幂等有两层：
 * <ol>
 *   <li>消费者层：`t_event_consume_log` 的 `(event_id, consumer)` 唯一键挡住重复投递；</li>
 *   <li>数据层：`INSERT IGNORE` + `uk_member_badge`，即使重复结算也不会双发。</li>
 * </ol>
 * 两层都保留，是因为它们防的不是同一件事：前者防重复消费，后者防"同一次消费里逻辑写错"。
 */
@Service
public class BadgeService {

    private static final Logger log = LoggerFactory.getLogger(BadgeService.class);

    /** 连续打卡只看最近 60 天：再长的连续天数对徽章没有意义，也避免全表扫。 */
    private static final int STREAK_WINDOW = 60;

    private final BadgeGateway badgeGateway;
    private final OutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;

    public BadgeService(BadgeGateway badgeGateway,
                        OutboxRepository outboxRepository,
                        ObjectMapper objectMapper) {
        this.badgeGateway = badgeGateway;
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
    }

    /**
     * 我的徽章：全部徽章 + 是否获得 + 当前进度。
     *
     * <p>未获得的也返回，前端才能显示"还差多少"。只返回已获得的列表对用户没用。
     */
    public List<BadgeVO> mine(Long memberId, LocalDate today) {
        Map<String, LocalDateTime> earned = badgeGateway.earnedOf(memberId);
        BadgeMetric metric = metricWithStreak(memberId, today);

        List<BadgeVO> result = new ArrayList<>();
        for (Badge badge : badgeGateway.all()) {
            BadgeRule rule = BadgeRule.of(badge.code()).orElse(null);
            if (rule == null) {
                result.add(new BadgeVO(badge.code(), badge.name(), badge.conditionDesc(),
                        badge.iconUrl(), earned.containsKey(badge.code()),
                        earned.get(badge.code()), BigDecimal.ZERO, 0, "", false));
                continue;
            }
            result.add(new BadgeVO(badge.code(), badge.name(), badge.conditionDesc(),
                    badge.iconUrl(), earned.containsKey(badge.code()), earned.get(badge.code()),
                    rule.progressOf(metric), rule.threshold(), rule.unit(), true));
        }
        return result;
    }

    /**
     * 结算徽章：把已达阈值、尚未获得的徽章授予该会员，并为每个新徽章写一条 outbox 事件。
     *
     * @return 本次新获得的徽章（可能为空）
     */
    @Transactional
    public List<Badge> awardAfterSession(Long memberId, LocalDate today) {
        Map<String, LocalDateTime> earned = badgeGateway.earnedOf(memberId);
        BadgeMetric metric = metricWithStreak(memberId, today);

        List<Badge> newly = new ArrayList<>();
        for (Badge badge : badgeGateway.all()) {
            if (earned.containsKey(badge.code())) {
                continue;
            }
            BadgeRule rule = BadgeRule.of(badge.code()).orElse(null);
            if (rule == null || !rule.reachedBy(metric)) {
                continue;
            }
            if (!badgeGateway.award(memberId, badge.id())) {
                // 并发下已被另一个请求授予：不重复发事件
                continue;
            }
            newly.add(badge);
            publish(BadgeEarnedEvent.of(badge, memberId));
            log.debug("徽章已授予 member={} code={}", memberId, badge.code());
        }
        return newly;
    }

    /**
     * 连续打卡天数：从最近一次训练日往前数，遇到断档即停。
     *
     * <p>为什么"最近一次超过昨天"就算 0：今天还没练不算断（用户晚上才练），
     * 但隔了一整天没练，连续就真的断了。这个口径要写进文档，否则和用户理解不一致。
     */
    int streakOf(List<LocalDate> datesDesc, LocalDate today) {
        if (datesDesc == null || datesDesc.isEmpty()) {
            return 0;
        }
        LocalDate latest = datesDesc.get(0);
        if (latest.isBefore(today.minusDays(1))) {
            return 0;
        }
        int streak = 1;
        for (int i = 1; i < datesDesc.size(); i++) {
            if (datesDesc.get(i).equals(datesDesc.get(i - 1).minusDays(1))) {
                streak++;
            } else {
                break;
            }
        }
        return streak;
    }

    private BadgeMetric metricWithStreak(Long memberId, LocalDate today) {
        BadgeMetric base = badgeGateway.metricOf(memberId);
        int streak = streakOf(badgeGateway.recentStatDates(memberId, STREAK_WINDOW), today);
        return new BadgeMetric(base.sessions(), base.tonnage(), streak, base.muscleGroups());
    }

    private void publish(BadgeEarnedEvent event) {
        try {
            outboxRepository.save(OutboxMessage.newPending(event.type(),
                    objectMapper.writeValueAsString(event)));
        } catch (JsonProcessingException e) {
            // 事件发不出去不能影响"徽章已授予"这个既成事实：记录后由人工补偿
            log.error("徽章事件序列化失败 member={} code={}", event.memberId(), event.badgeCode(), e);
        }
    }
}