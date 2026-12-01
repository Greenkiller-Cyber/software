package com.fitmate.coach.application.dto;

import com.fitmate.stats.domain.TonnagePoint;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 教练查看单个学员的训练摘要。
 *
 * @param points SUMMARY 授权时为 null（不给逐日明细），DETAIL 时才返回
 */
public record MemberSummaryVO(
        Long memberId,
        String scope,
        LocalDate from,
        LocalDate to,
        BigDecimal totalTonnage,
        int totalSets,
        int trainedDays,
        List<TonnagePoint> points
) {
}