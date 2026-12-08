package com.fitmate.coach.controller.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 教练完成申请时的回复（FR-20）。
 */
public record CoachRequestReplyRequest(
        @NotBlank(message = "回复不能为空")
        @Size(max = 500, message = "回复最多 500 字")
        String reply
) {
}