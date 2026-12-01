package com.fitmate.coach.application.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 教练视角的"我的学员"列表项。
 *
 * <p>只暴露聚合数字（近 7 天容量、最近训练日），不含逐日明细 —— 明细要走 summary 接口，
 * 那里会按 SUMMARY / DETAIL 授权范围再判一次。
 */
public record CoachMemberVO(
        Long memberId,
        String nickname,
        String scope,
        LocalDateTime expireAt,
        LocalDate lastTrainDate,
        java.math.BigDecimal tonnage7d
) {
}