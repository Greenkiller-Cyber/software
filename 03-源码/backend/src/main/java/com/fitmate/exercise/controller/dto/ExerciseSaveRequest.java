package com.fitmate.exercise.controller.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 管理端新增 / 修改动作的入参。
 *
 * <p>新增与修改共用一份：字段完全一致，拆成两个 record 只会让两边慢慢长歪。
 * 状态（启用/停用）不在这里，它走单独的启停接口。
 */
public record ExerciseSaveRequest(
        @NotBlank(message = "动作名不能为空")
        @Size(max = 64, message = "动作名最多 64 字")
        String name,

        @NotBlank(message = "请选择主肌群")
        String muscleGroup,

        @NotBlank(message = "请选择器械")
        String equipment,

        @NotNull(message = "请填写难度")
        @Min(value = 1, message = "难度 1–4")
        @Max(value = 4, message = "难度 1–4")
        Integer difficulty,

        @Size(max = 255, message = "示范素材地址最多 255 字")
        String demoUrl,

        @Size(max = 500, message = "动作要领最多 500 字")
        String tips
) {
}