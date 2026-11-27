package com.fitmate.execution.application;

import java.math.BigDecimal;

/**
 * 记录一组的入参。
 */
public record RecordSetCommand(
        Long memberId,
        Long sessionId,
        Long exerciseId,
        int setIndex,
        BigDecimal weightKg,
        int reps,
        Integer rpe,
        String clientToken
) {
}