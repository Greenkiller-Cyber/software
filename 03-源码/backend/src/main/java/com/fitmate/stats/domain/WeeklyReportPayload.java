package com.fitmate.stats.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 周报内容（落库时序列化为 `t_weekly_report.payload_json`）。
 *
 * <p>周报是**快照**：生成之后数据变了也不回改，因为"上周你练了多少"是历史结论，
 * 不该被后续补录影响。需要最新口径就重新生成（upsert 覆盖）。
 *
 * @param weekStart      周一日期
 * @param totalTonnage   本周总容量
 * @param totalSets      本周总组数
 * @param trainingDays   本周训练天数（有组次记录的天）
 * @param bestDate       容量最高的一天，无训练为 null
 * @param bestTonnage    容量最高那天的容量
 * @param plannedDays    计划内的训练日数（无计划为 0）
 * @param doneDays       计划内已完成的天数
 * @param completionRate 完成率 = doneDays / plannedDays，无计划时为 null
 * @param prevTonnage    上周总容量，用于对比
 * @param muscles        肌群分布，按容量降序
 * @param advice         建议（由规则生成，不是随机文案）
 */
public record WeeklyReportPayload(LocalDate weekStart,
                                  BigDecimal totalTonnage,
                                  int totalSets,
                                  int trainingDays,
                                  LocalDate bestDate,
                                  BigDecimal bestTonnage,
                                  int plannedDays,
                                  int doneDays,
                                  Double completionRate,
                                  BigDecimal prevTonnage,
                                  List<MuscleShare> muscles,
                                  List<String> advice) {
}