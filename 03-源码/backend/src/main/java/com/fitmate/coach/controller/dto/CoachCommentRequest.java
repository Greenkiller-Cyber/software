package com.fitmate.coach.controller.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 教练写点评的请求体。
 *
 * <p>长度与范围在这里先挡一遍（400），业务层再校验一次（防内部调用绕过 controller）。
 * 两条都要，不能只留一条：校验注解是"对外契约"，业务校验是"对内部调用者的最后一道门"。
 *
 * @param targetType SESSION / PLAN
 * @param rating     1–5，可空
 */
public record CoachCommentRequest(
        @NotNull(message = "学员不能为空")
        Long memberId,

        @NotBlank(message = "点评对象类型不能为空")
        String targetType,

        @NotNull(message = "点评对象不能为空")
        Long targetId,

        @Min(value = 1, message = "评分最小为 1")
        @Max(value = 5, message = "评分最大为 5")
        Integer rating,

        @NotBlank(message = "点评内容不能为空")
        @Size(min = 10, max = 500, message = "点评内容需 10–500 字")
        String content
) {
}