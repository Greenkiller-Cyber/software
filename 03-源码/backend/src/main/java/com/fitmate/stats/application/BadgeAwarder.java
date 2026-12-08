package com.fitmate.stats.application;

import com.fitmate.execution.domain.SessionFinishedEvent;
import com.fitmate.stats.domain.EventConsumeLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/**
 * 训练结束 → 结算徽章（第四个事件消费者）。
 *
 * <p>消费者名 `badge-award` 与 `session-notify` 不同，因此两者对同一个事件各有独立的
 * 消费游标，互不阻塞：通知失败重试时，徽章不会重复结算。
 *
 * <p>结算日期用 `finishedAt` 的日期而不是 `LocalDate.now()`：
 * 补数据/重放事件时"当天"应当是被重放的那一天，否则连续打卡会被算错。
 */
@Service
public class BadgeAwarder {

    private static final Logger log = LoggerFactory.getLogger(BadgeAwarder.class);
    private static final String CONSUMER = "badge-award";

    private final EventConsumeLogRepository consumeLogRepository;
    private final BadgeService badgeService;

    public BadgeAwarder(EventConsumeLogRepository consumeLogRepository, BadgeService badgeService) {
        this.consumeLogRepository = consumeLogRepository;
        this.badgeService = badgeService;
    }

    @Transactional
    public void onSessionFinished(SessionFinishedEvent event) {
        if (!consumeLogRepository.markConsumed(event.eventId(), CONSUMER)) {
            log.debug("重复的会话结束事件已跳过 eventId={}", event.eventId());
            return;
        }
        LocalDate day = event.finishedAt() == null
                ? LocalDate.now()
                : event.finishedAt().toLocalDate();
        var newly = badgeService.awardAfterSession(event.memberId(), day);
        log.debug("徽章结算完成 member={} 新获得={}", event.memberId(), newly.size());
    }
}