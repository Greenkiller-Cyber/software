package com.fitmate.plan.controller.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * 动作替换请求（FR-11）。
 *
 * <p>只允许"同肌群换动作"，不允许改器械或改肌群 —— 那已经不是替换，是重新排计划。
 * 所以请求体里没有 sets/reps：**替换不改训练量**，要改量请走后续的"调整组次"。
 *
 * @param dayIndex       第几练（1 起，对应快照里的 dayIndex，不是日历天）
 * @param fromExerciseId 被替换的动作
 * @param toExerciseId   替换成的动作
 */
public record SwapExerciseRequest(
        @NotNull @Min(1) Integer dayIndex,
        @NotNull Long fromExerciseId,
        @NotNull Long toExerciseId
) {
}