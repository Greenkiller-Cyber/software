package com.fitmate.plan.domain;

import java.time.LocalDate;

/**
 * 计划中的一个训练日。
 *
 * @param weekIndex 第几周（1 起）
 * @param dayIndex  本周第几练（1 起）
 * @param planDate  计划日期，生成时按周推算
 */
public record PlanDay(
        Long id,
        Long planId,
        int weekIndex,
        int dayIndex,
        LocalDate planDate,
        String focus,
        PlanDayStatus status
) {
}