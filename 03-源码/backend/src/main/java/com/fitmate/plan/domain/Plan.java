package com.fitmate.plan.domain;

import java.time.LocalDate;

/**
 * 计划实例。
 *
 * <p>`snapshotJson` 保存生成时的完整结构：模板日后被下架、改版，历史计划照旧可读。
 * 这是"快照而非引用"的取舍 —— 代价是同样的动作信息存了两份，收益是历史不可变。
 */
public record Plan(
        Long id,
        Long memberId,
        Long sourceTemplateId,
        TrainingGoal goal,
        LocalDate startDate,
        int totalWeeks,
        int currentWeek,
        PlanStatus status,
        String snapshotJson
) {

    public boolean isActive() {
        return status == PlanStatus.ACTIVE;
    }
}