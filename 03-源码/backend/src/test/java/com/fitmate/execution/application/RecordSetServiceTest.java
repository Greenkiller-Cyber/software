package com.fitmate.execution.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import com.fitmate.common.outbox.OutboxMessage;
import com.fitmate.common.outbox.OutboxRepository;
import com.fitmate.execution.domain.SetRecord;
import com.fitmate.execution.domain.SetRecordRepository;
import com.fitmate.execution.domain.SessionRepository;
import com.fitmate.execution.domain.SessionStatus;
import com.fitmate.execution.domain.WorkoutSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

/**
 * 打卡写路径的核心行为：幂等、归属校验、状态校验、事件落 Outbox。
 *
 * <p>用内存伪实现而不是 Mockito：JDK 21 下 inline mock maker 需要 attach agent，
 * 本机会失败；手写伪实现反而把"仓储应该做什么"写清楚了。
 */
class RecordSetServiceTest {

    private FakeSessionRepository sessionRepository;
    private FakeSetRecordRepository setRecordRepository;
    private FakeOutboxRepository outboxRepository;
    private RecordSetService service;

    private static final long MEMBER = 1L;
    private static final long SESSION = 10L;

    @BeforeEach
    void setUp() {
        sessionRepository = new FakeSessionRepository();
        setRecordRepository = new FakeSetRecordRepository();
        outboxRepository = new FakeOutboxRepository();
        service = new RecordSetService(sessionRepository, setRecordRepository, outboxRepository,
                new ObjectMapper().findAndRegisterModules());
        sessionRepository.save(new WorkoutSession(SESSION, null, MEMBER,
                LocalDateTime.now().minusMinutes(10), null, null, SessionStatus.ONGOING));
    }

    @Test
    @DisplayName("首次记录：写入组次并落一条 Outbox 事件")
    void recordsFirstSetAndWritesOutbox() {
        RecordSetResult result = service.record(command("token-1", 100, 8));

        assertThat(result.duplicated()).isFalse();
        assertThat(result.tonnage()).isEqualByComparingTo("800");
        assertThat(setRecordRepository.byToken).hasSize(1);
        assertThat(outboxRepository.saved).hasSize(1);
        assertThat(outboxRepository.saved.get(0).eventType()).isEqualTo("stat.daily.aggregate");
    }

    @Test
    @DisplayName("相同 clientToken 重复提交：返回首次结果，不重复写库与事件")
    void duplicateClientTokenIsIdempotent() {
        RecordSetResult first = service.record(command("token-2", 100, 8));
        RecordSetResult second = service.record(command("token-2", 100, 8));

        assertThat(second.duplicated()).isTrue();
        assertThat(second.setRecordId()).isEqualTo(first.setRecordId());
        assertThat(setRecordRepository.byToken).hasSize(1);
        assertThat(outboxRepository.saved).hasSize(1);
    }

    @Test
    @DisplayName("向他人会话写入：403，且不落库")
    void rejectsOtherMembersSession() {
        RecordSetCommand cmd = new RecordSetCommand(999L, SESSION, 1L, 1,
                new BigDecimal("60"), 10, null, "token-3");

        BizException ex = catchThrowableOfType(() -> service.record(cmd), BizException.class);
        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN);
        assertThat(setRecordRepository.byToken).isEmpty();
    }

    @Test
    @DisplayName("已结束会话追加记录：409（历史不可篡改）")
    void rejectsFinishedSession() {
        sessionRepository.save(new WorkoutSession(SESSION, null, MEMBER,
                LocalDateTime.now().minusHours(1), LocalDateTime.now(), 3600, SessionStatus.FINISHED));

        BizException ex = catchThrowableOfType(() -> service.record(command("token-4", 60, 10)), BizException.class);
        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.CONFLICT);
    }

    @Test
    @DisplayName("非法次数（0）：400，领域对象构造即拒绝")
    void rejectsInvalidReps() {
        BizException ex = catchThrowableOfType(() -> service.record(command("token-5", 60, 0)), BizException.class);
        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PARAM_INVALID);
        assertThat(outboxRepository.saved).isEmpty();
    }

    @Test
    @DisplayName("会话不存在：404")
    void rejectsMissingSession() {
        RecordSetCommand cmd = new RecordSetCommand(MEMBER, 404L, 1L, 1,
                new BigDecimal("60"), 10, null, "token-6");

        BizException ex = catchThrowableOfType(() -> service.record(cmd), BizException.class);
        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
    }

    private RecordSetCommand command(String token, int weight, int reps) {
        return new RecordSetCommand(MEMBER, SESSION, 1L, 1, BigDecimal.valueOf(weight), reps, 8, token);
    }

    // ---------------- 伪实现 ----------------

    static class FakeSessionRepository implements SessionRepository {
        final Map<Long, WorkoutSession> store = new HashMap<>();

        @Override
        public WorkoutSession save(WorkoutSession session) {
            WorkoutSession saved = session.id() == null
                    ? new WorkoutSession(SESSION, session.planDayId(), session.memberId(),
                    session.startedAt(), session.finishedAt(), session.durationSec(), session.status())
                    : session;
            store.put(saved.id(), saved);
            return saved;
        }

        @Override
        public Optional<WorkoutSession> findById(Long id) {
            return Optional.ofNullable(store.get(id));
        }
    }

    static class FakeSetRecordRepository implements SetRecordRepository {
        final Map<String, SetRecord> byToken = new HashMap<>();
        private long sequence = 100;

        @Override
        public SetRecord save(SetRecord record) {
            SetRecord saved = new SetRecord(++sequence, record.sessionId(), record.exerciseId(),
                    record.setIndex(), record.weightKg(), record.reps(), record.rpe(), record.clientToken());
            byToken.put(record.clientToken(), saved);
            return saved;
        }

        @Override
        public Optional<SetRecord> findByClientToken(String clientToken) {
            return Optional.ofNullable(byToken.get(clientToken));
        }
    }

    static class FakeOutboxRepository implements OutboxRepository {
        final List<OutboxMessage> saved = new ArrayList<>();

        @Override
        public void save(OutboxMessage message) {
            saved.add(message);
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