package com.fitmate.admin.controller.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 提交教练资质。
 *
 * <p>只校验"格式"，业务上的"能不能提交"（已通过 / 审核中）在服务层判断 ——
 * 校验注解失败是 400，状态冲突是 409，两者语义不同。
 *
 * @param certifications 资质证明（证书编号或证明链接）
 * @param years          从业年限
 * @param intro          简介
 */
public record CoachQualificationRequest(
        @NotBlank(message = "请填写资质证明")
        @Size(max = 255, message = "资质证明不能超过 255 字")
        String certifications,

        @Min(value = 0, message = "从业年限不能为负")
        @Max(value = 60, message = "从业年限不能超过 60 年")
        Integer years,

        @Size(max = 500, message = "简介不能超过 500 字")
        String intro
) {
}