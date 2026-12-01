package com.fitmate.plan.domain;

/**
 * 模板中的一个动作项。
 *
 * @param dayIndex 第几个训练日（1 起）
 * @param orderNo  当日顺序（1 起）
 */
public record TemplateItem(
        int dayIndex,
        int orderNo,
        Long exerciseId,
        String exerciseName,
        int sets,
        int reps,
        int restSec
) {
}