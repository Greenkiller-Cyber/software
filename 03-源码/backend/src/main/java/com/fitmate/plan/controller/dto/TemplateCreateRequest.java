package com.fitmate.plan.controller.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 教练新建模板。
 *
 * <p>草稿阶段就要填完整：名称、目标、每周天数、动作清单。
 * 为什么不支持"先建空壳再填动作"—— 空模板一旦被误提交审核，审核员看到的是一张白纸。
 */
public record TemplateCreateRequest(
        @NotBlank(message = "模板名不能为空")
        @Size(max = 64, message = "模板名最多 64 字")
        String name,

        @Size(max = 255, message = "简介最多 255 字")
        String description,

        @NotBlank(message = "请选择适配目标")
        String goal,

        @Min(value = 1, message = "每周至少 1 天")
        @Max(value = 7, message = "每周最多 7 天")
        int daysPerWeek,

        @NotEmpty(message = "至少添加一个动作")
        @Size(max = 60, message = "动作项最多 60 条")
        List<@Valid TemplateItemRequest> items
) {
}