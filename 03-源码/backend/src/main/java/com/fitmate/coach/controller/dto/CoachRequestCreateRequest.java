package com.fitmate.coach.controller.dto;

import com.fitmate.coach.domain.RequestType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * 发起申请（FR-20）。
 *
 * @param type          带训 / 答疑；带训必须给 `preferredDate`
 * @param preferredDate 期望日期，不能早于今天
 */
public record CoachRequestCreateRequest(
        @NotNull(message = "教练不能为空")
        Long coachId,
        @NotNull(message = "申请类型不能为空")
        RequestType type,
        @NotBlank(message = "标题不能为空")
        @Size(max = 80, message = "标题最多 80 字")
        String title,
        @NotBlank(message = "说明不能为空")
        @Size(max = 500, message = "说明最多 500 字")
        String content,
        LocalDate preferredDate
) {
}