package com.fitmate.execution.controller.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * 记录一组的请求体。
 *
 * <p>clientToken 由前端在"点击记录"时生成（UUID），网络重试时复用同一个值 ——
 * 这是幂等的前提，不是可选参数。
 */
public record SetRecordRequest(
        @NotNull(message = "exerciseId 不能为空")
        Long exerciseId,

        @Min(value = 1, message = "组序号从 1 开始")
        int setIndex,

        @NotNull(message = "重量不能为空")
        @DecimalMin(value = "0", message = "重量不能为负")
        BigDecimal weightKg,

        @Min(value = 1, message = "次数至少为 1")
        @Max(value = 100, message = "次数不能超过 100")
        int reps,

        @Min(value = 1, message = "RPE 最小为 1")
        @Max(value = 10, message = "RPE 最大为 10")
        Integer rpe,

        @NotBlank(message = "clientToken 不能为空")
        @Size(max = 64, message = "clientToken 过长")
        String clientToken
) {
}