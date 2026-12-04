package com.fitmate.stats.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 周报快照。
 *
 * @param id          主键
 * @param memberId    用户
 * @param weekStart   周一日期
 * @param payload     内容
 * @param generatedAt 生成时间
 * @param finalWeek   是否为"已结束的周"。进行中的周只实时算、不落快照
 */
public record WeeklyReport(Long id,
                           Long memberId,
                           LocalDate weekStart,
                           WeeklyReportPayload payload,
                           LocalDateTime generatedAt,
                           boolean finalWeek) {
}