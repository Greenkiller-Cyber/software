package com.fitmate.plan.application.dto;

import java.util.List;

/**
 * 计划完成度（FR-12 / FR-23）。
 *
 * <p>为什么单独一个接口而不是塞进 `PlanVO`：完成度是"会变的读数"，计划结构是"生成时的快照"。
 * 两者刷新频率不同 —— 看板每分钟刷完成度，但没必要每次把 20 个训练日 + 全部动作重新传一遍。
 *
 * @param planned         计划内训练日总数
 * @param done            已完成（DONE）天数
 * @param skipped         已跳过（SKIPPED）天数
 * @param completionRate  完成率百分比（done / planned，四舍五入）；planned 为 0 时为 null
 * @param elapsedRate     时间进度百分比（已过去的天数 / 计划总天数），用于对照"进度是否落后"
 * @param weeks           逐周明细，按周次升序
 */
public record PlanProgressVO(
        Long planId,
        int totalWeeks,
        int currentWeek,
        int planned,
        int done,
        int skipped,
        Integer completionRate,
        Integer elapsedRate,
        List<WeekProgress> weeks
) {

    /**
     * @param weekIndex  第几周（1 起）
     * @param planned    本周计划训练日数
     * @param done       本周已完成数
     * @param rate       本周完成率百分比；planned 为 0 时为 null
     * @param state      NOT_STARTED / ONGOING / FINISHED —— 由周次与当前周比较得出
     */
    public record WeekProgress(
            int weekIndex,
            int planned,
            int done,
            Integer rate,
            String state
    ) {
    }
}