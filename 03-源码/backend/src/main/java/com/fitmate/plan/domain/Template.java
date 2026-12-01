package com.fitmate.plan.domain;

/**
 * 训练模板（只读视图：计划生成只关心"哪些已发布的模板可选"）。
 */
public record Template(
        Long id,
        String name,
        TrainingGoal goal,
        int daysPerWeek
) {
}