package com.fitmate.coach.controller.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * 授权请求。
 *
 * @param scope     可见范围，缺省 SUMMARY（最小可见）
 * @param validDays 有效天数，缺省 90
 */
public record GrantAuthorizationRequest(
        @NotNull(message = "教练 ID 不能为空") Long coachId,
        String scope,
        @Min(value = 1, message = "有效期至少 1 天")
        @Max(value = 365, message = "有效期最多 365 天")
        Integer validDays
) {
}