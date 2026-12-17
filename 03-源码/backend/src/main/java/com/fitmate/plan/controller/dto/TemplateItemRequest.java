package com.fitmate.plan.controller.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * 模板中的一个动作项（新建 / 修改模板时随表单一起提交）。
 */
public record TemplateItemRequest(
        @Min(value = 1, message = "训练日从 1 开始")
        @Max(value = 7, message = "训练日最多 7")
        int dayIndex,

        @Min(value = 1, message = "顺序从 1 开始")
        @Max(value = 20, message = "单日动作最多 20 个")
        int orderNo,

        @NotNull(message = "请选择动作")
        Long exerciseId,

        @Min(value = 1, message = "组数至少 1")
        @Max(value = 20, message = "组数最多 20")
        int sets,

        @Min(value = 1, message = "次数至少 1")
        @Max(value = 200, message = "次数最多 200（秒数也在此范围）")
        int reps,

        @Min(value = 0, message = "组间休息不能为负")
        @Max(value = 600, message = "组间休息最多 600 秒")
        int restSec
) {
}