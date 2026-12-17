package com.fitmate.plan.controller.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 教练修改自己的草稿模板。
 *
 * <p>刻意不允许改 goal：模板的适配目标决定了它出现在哪个目标分组下，
 * 改 goal 等于换了一个产品；真要换目标，删掉重建更干净。
 */
public record TemplateUpdateRequest(
        @NotBlank(message = "模板名不能为空")
        @Size(max = 64, message = "模板名最多 64 字")
        String name,

        @Size(max = 255, message = "简介最多 255 字")
        String description,

        @Min(value = 1, message = "每周至少 1 天")
        @Max(value = 7, message = "每周最多 7 天")
        int daysPerWeek,

        @NotEmpty(message = "至少添加一个动作")
        @Size(max = 60, message = "动作项最多 60 条")
        List<@Valid TemplateItemRequest> items
) {
}