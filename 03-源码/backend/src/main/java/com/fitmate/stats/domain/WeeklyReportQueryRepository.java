package com.fitmate.stats.domain;

import java.time.LocalDate;

/**
 * 周报的补充数据源：肌群分布 + 计划完成情况。
 *
 * <p>与 {@link DailyStatRepository} 分开：日聚合是"按天"的口径，这两个是"按肌群/按计划"的口径，
 * 合成一个接口会让实现类同时依赖三张不相干的表。
 */
public interface WeeklyReportQueryRepository {

    /** 区间内按肌群汇总的容量与组数，按容量降序。 */
    java.util.List<MuscleShare> muscleShares(Long memberId, LocalDate from, LocalDate to);

    /** 计划内训练日统计：planned 计划天数，done 已完成天数。 */
    PlanProgress planProgress(Long memberId, LocalDate from, LocalDate to);

    /**
     * 计划进度。
     *
     * @param planned 计划内训练日总数
     * @param done    其中状态为 DONE 的天数
     */
    record PlanProgress(int planned, int done) {
        public static PlanProgress empty() {
            return new PlanProgress(0, 0);
        }
    }
}