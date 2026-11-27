package com.fitmate.stats.application;

import com.fitmate.execution.domain.SetRecordedEvent;
import com.fitmate.stats.domain.DailyStatRepository;
import com.fitmate.stats.domain.EventConsumeLogRepository;
import com.fitmate.stats.domain.TonnagePoint;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 消费端幂等：同一条事件重复投递只能累加一次。
 */
class DailyStatAggregatorTest {

    private FakeConsumeLog consumeLog;
    private FakeDailyStatRepository dailyStatRepository;
    private DailyStatAggregator aggregator;

    @BeforeEach
    void setUp() {
        consumeLog = new FakeConsumeLog();
        dailyStatRepository = new FakeDailyStatRepository();
        aggregator = new DailyStatAggregator(consumeLog, dailyStatRepository);
    }

    @Test
    @DisplayName("首次消费：写入一条聚合")
    void appliesFirstEvent() {
        aggregator.onSetRecorded(event("SET:1:v1", "100"));

        assertThat(dailyStatRepository.applied).hasSize(1);
        assertThat(dailyStatRepository.applied.get(0).weightKg()).isEqualByComparingTo("100");
    }

    @Test
    @DisplayName("重复消费：同一 eventId 不再累加（至少一次投递下的正确性）")
    void ignoresDuplicateEvent() {
        SetRecordedEvent e = event("SET:2:v1", "80");

        aggregator.onSetRecorded(e);
        aggregator.onSetRecorded(e);
        aggregator.onSetRecorded(e);

        assertThat(dailyStatRepository.applied).hasSize(1);
    }

    private SetRecordedEvent event(String eventId, String weight) {
        return new SetRecordedEvent(eventId, 1L, 10L, 100L, LocalDate.of(2026, 11, 27),
                new BigDecimal(weight), 8, LocalDateTime.now());
    }

    static class FakeConsumeLog implements EventConsumeLogRepository {
        final Set<String> consumed = new HashSet<>();

        @Override
        public boolean markConsumed(String eventId, String consumer) {
            return consumed.add(eventId + "|" + consumer);
        }
    }

    record Applied(Long memberId, LocalDate date, BigDecimal weightKg, int reps) {
    }

    static class FakeDailyStatRepository implements DailyStatRepository {
        final List<Applied> applied = new ArrayList<>();

        @Override
        public void addSet(Long memberId, LocalDate statDate, BigDecimal weightKg, int reps) {
            applied.add(new Applied(memberId, statDate, weightKg, reps));
        }

        @Override
        public List<TonnagePoint> findRange(Long memberId, LocalDate from, LocalDate to) {
            return List.of();
        }
    }
}