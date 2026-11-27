package com.fitmate.execution.domain;

import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;

import java.math.BigDecimal;

/**
 * 组次记录（最细粒度的事实）。一次训练由若干组构成，容量 = Σ(重量 × 次数)。
 *
 * <p>校验放在构造器里：非法数据**不可能**被创建出来，而不是靠调用方记得校验。
 * 注意重量用 {@link BigDecimal}，不用 float/double（§5.7 规范）。
 *
 * @param rpe         主观强度 1–10，可为空
 * @param clientToken 客户端幂等键，由前端生成（UUID），用于网络重试去重
 */
public record SetRecord(
        Long id,
        Long sessionId,
        Long exerciseId,
        int setIndex,
        BigDecimal weightKg,
        int reps,
        Integer rpe,
        String clientToken
) {

    private static final int MAX_REPS = 100;
    private static final int MAX_SETS = 50;

    public SetRecord {
        if (setIndex < 1 || setIndex > MAX_SETS) {
            throw new BizException(ErrorCode.PARAM_INVALID, "组序号必须在 1–" + MAX_SETS + " 之间");
        }
        if (weightKg == null || weightKg.signum() < 0) {
            throw new BizException(ErrorCode.PARAM_INVALID, "重量不能为负");
        }
        if (reps < 1 || reps > MAX_REPS) {
            throw new BizException(ErrorCode.PARAM_INVALID, "次数必须在 1–" + MAX_REPS + " 之间");
        }
        if (rpe != null && (rpe < 1 || rpe > 10)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "RPE 必须在 1–10 之间");
        }
        if (clientToken == null || clientToken.isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "缺少 clientToken（幂等键）");
        }
    }

    /**
     * 本组容量。自重动作重量记 0，容量为 0 —— 这是刻意的口径：
     * 自重训练的"进步"靠次数与组数体现，不应伪造重量。
     */
    public BigDecimal tonnage() {
        return weightKg.multiply(BigDecimal.valueOf(reps));
    }
}