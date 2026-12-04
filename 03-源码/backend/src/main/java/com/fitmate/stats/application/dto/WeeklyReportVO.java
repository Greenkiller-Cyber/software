package com.fitmate.stats.application.dto;

import com.fitmate.stats.domain.MuscleShare;
import com.fitmate.stats.domain.WeeklyReport;
import com.fitmate.stats.domain.WeeklyReportPayload;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 周报响应（IF-06）。
 *
 * @param weekStart      周一日期
 * @param weekEnd        周日日期
 * @param totalTonnage   总容量
 * @param totalSets      总组数
 * @param trainingDays   训练天数
 * @param bestDate       最佳日
 * @param bestTonnage    最佳日容量
 * @param plannedDays    计划天数
 * @param doneDays       完成天数
 * @param completionRate 完成率（%），无计划为 null
 * @param prevTonnage    上周容量
 * @param tonnageDelta   与上周的差值（正为进步）
 * @param muscles        肌群分布
 * @param advice         建议
 * @param finalWeek      是否为已结束的周（false 表示实时数据，还会变）
 * @param generatedAt    生成时间
 */
public record WeeklyReportVO(LocalDate weekStart,
                             LocalDate weekEnd,
                             BigDecimal totalTonnage,
                             int totalSets,
                             int trainingDays,
                             LocalDate bestDate,
                             BigDecimal bestTonnage,
                             int plannedDays,
                             int doneDays,
                             Double completionRate,
                             BigDecimal prevTonnage,
                             BigDecimal tonnageDelta,
                             List<MuscleShare> muscles,
                             List<String> advice,
                             boolean finalWeek,
                             LocalDateTime generatedAt) {

    public static WeeklyReportVO from(WeeklyReport report) {
        WeeklyReportPayload p = report.payload();
        return new WeeklyReportVO(report.weekStart(), report.weekStart().plusDays(6),
                p.totalTonnage(), p.totalSets(), p.trainingDays(), p.bestDate(), p.bestTonnage(),
                p.plannedDays(), p.doneDays(), p.completionRate(), p.prevTonnage(),
                p.totalTonnage().subtract(p.prevTonnage()), p.muscles(), p.advice(),
                report.finalWeek(), report.generatedAt());
    }
}