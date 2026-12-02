package com.fitmate.execution.domain;

import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 会话领域规则。
 *
 * <p>第一个用例是真实故障的回归测试：`started_at` 是 `DATETIME`（无小数位），
 * MySQL 会把 `.677` 四舍五入成下一秒，于是"刚开会话就结束"时 `startedAt > now()`，
 * `Duration.toSeconds()` 返回 -1，写进 `INT UNSIGNED` 报 out of range → 500（2026-12-02 实测）。
 */
class WorkoutSessionTest {

    @Test
    @DisplayName("开始时间因 DATETIME 取整而“在将来”：时长夹紧为 0，不写负数")
    void clampsNegativeDuration() {
        WorkoutSession session = new WorkoutSession(1L, null, 1L,
                LocalDateTime.now().plusSeconds(2), null, null, SessionStatus.ONGOING);

        WorkoutSession finished = session.finish();

        assertEquals(0, finished.durationSec(), "负时长必须夹紧为 0，否则 INT UNSIGNED 会拒绝写入");
        assertEquals(SessionStatus.FINISHED, finished.status());
    }

    @Test
    @DisplayName("正常结束：时长按秒计算且非负")
    void computesDuration() {
        WorkoutSession session = new WorkoutSession(1L, null, 1L,
                LocalDateTime.now().minusSeconds(90), null, null, SessionStatus.ONGOING);

        WorkoutSession finished = session.finish();

        assertTrue(finished.durationSec() >= 90, "应为 90 秒左右，实际 " + finished.durationSec());
        assertTrue(finished.finishedAt().isAfter(finished.startedAt()));
    }

    @Test
    @DisplayName("重复结束：幂等，返回自身")
    void finishIsIdempotent() {
        WorkoutSession finished = new WorkoutSession(1L, null, 1L,
                LocalDateTime.now().minusMinutes(5), LocalDateTime.now(), 300, SessionStatus.FINISHED);

        assertSame(finished, finished.finish());
    }

    @Test
    @DisplayName("已结束的会话拒绝继续记录（防止结束后补录篡改历史）")
    void rejectsRecordingAfterFinish() {
        WorkoutSession finished = new WorkoutSession(1L, null, 1L,
                LocalDateTime.now().minusMinutes(5), LocalDateTime.now(), 300, SessionStatus.FINISHED);

        BizException ex = assertThrows(BizException.class, finished::assertRecordable);
        assertEquals(ErrorCode.CONFLICT, ex.getErrorCode());
    }
}