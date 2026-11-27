package com.fitmate.stats.application;

import com.fitmate.execution.domain.SetRecordedEvent;
import com.fitmate.stats.domain.DailyStatRepository;
import com.fitmate.stats.domain.EventConsumeLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 日统计聚合消费者。
 *
 * <p>幂等顺序很关键：**先写消费日志（唯一约束），再改聚合值**，且两者同一事务。
 * 顺序反过来（先改值再记日志）在崩溃时会重复累加。
 */
@Service
public class DailyStatAggregator {

    private static final Logger log = LoggerFactory.getLogger(DailyStatAggregator.class);
    private static final String CONSUMER = "daily-stat";

    private final EventConsumeLogRepository consumeLogRepository;
    private final DailyStatRepository dailyStatRepository;

    public DailyStatAggregator(EventConsumeLogRepository consumeLogRepository,
                               DailyStatRepository dailyStatRepository) {
        this.consumeLogRepository = consumeLogRepository;
        this.dailyStatRepository = dailyStatRepository;
    }

    @Transactional
    public void onSetRecorded(SetRecordedEvent event) {
        if (!consumeLogRepository.markConsumed(event.eventId(), CONSUMER)) {
            log.debug("重复事件已跳过 eventId={}", event.eventId());
            return;
        }
        dailyStatRepository.addSet(event.memberId(), event.statDate(), event.weightKg(), event.reps());
        log.debug("日聚合已更新 member={} date={} +{}kg", event.memberId(), event.statDate(), event.weightKg());
        // 缓存失效留待第 10 周接入 Redis（ADR-004）：删除 member:{id}:tonnage:{date} 前缀键
    }
}