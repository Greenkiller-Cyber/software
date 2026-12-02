package com.fitmate.execution.domain;

import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 训练会话（一次实际训练）。属于"不可变事实"：一旦结束，组次记录不再允许追加。
 *
 * @param planDayId  关联的计划训练日，自由训练可为 null
 * @param startedAt  开始时间
 * @param finishedAt 结束时间，未结束为 null
 */
public record WorkoutSession(
        Long id,
        Long planDayId,
        Long memberId,
        LocalDateTime startedAt,
        LocalDateTime finishedAt,
        Integer durationSec,
        SessionStatus status
) {

    public static WorkoutSession start(Long memberId, Long planDayId) {
        return new WorkoutSession(null, planDayId, memberId, LocalDateTime.now(), null, null, SessionStatus.ONGOING);
    }

    /**
     * 结束会话。重复结束是幂等的（已结束则原样返回），避免前端重试导致 409。
     *
     * <p>**时长必须夹紧到 ≥ 0**：`started_at` 落库时是 `DATETIME`（无小数位），
     * MySQL 会把 `15:15:27.677` 四舍五入成 `15:15:28` —— 比真实开始时间晚了最多 0.5 秒。
     * 若用户"开完立刻结束"，读回来的 startedAt 就比 now() 还晚；
     * `Duration.between` 得到 -38ms，而它的 `toSeconds()` 返回 **-1**（不是 0），
     * 写进 `duration_sec INT UNSIGNED` 直接 out of range → 500。
     * 这个坑在联调通知模块时被撞出来（见 usage-log 第 9 条）。
     */
    public WorkoutSession finish() {
        if (status != SessionStatus.ONGOING) {
            return this;
        }
        LocalDateTime end = LocalDateTime.now();
        long delta = Duration.between(startedAt, end).toSeconds();
        int seconds = (int) Math.max(0, delta);
        return new WorkoutSession(id, planDayId, memberId, startedAt, end, seconds, SessionStatus.FINISHED);
    }

    /**
     * 是否允许写入组次记录。已结束/已放弃的会话拒绝追加 —— 这是审计意义上的硬约束：
     * 不能让用户靠"结束后再补录"的方式篡改历史训练量。
     */
    public void assertRecordable() {
        if (status != SessionStatus.ONGOING) {
            throw new BizException(ErrorCode.CONFLICT, "会话已结束，不能继续记录");
        }
    }
}