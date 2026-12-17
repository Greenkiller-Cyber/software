package com.fitmate.plan.application.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * 计划视图。一次返回「计划头 + 全部训练日 + 每日动作」，
 * 避免前端为了渲染一周训练再发 4 个请求。
 */
public record PlanVO(
        Long id,
        String goal,
        String status,
        LocalDate startDate,
        int totalWeeks,
        int currentWeek,
        List<DayVO> days,
        /** 来源模板名（模板被删/改名为空）—— 让会员知道自己在练哪套计划 */
        String templateName
) {

    /**
     * @param id    训练日 ID —— 必须暴露：开始训练要把它作为 `planDayId` 传给
     *              `POST /sessions`，否则"从计划进入训练"这条主路径根本走不通
     * @param items 来自生成时的快照：模板改版/下架不影响已生成的计划
     */
    public record DayVO(
            Long id,
            int weekIndex,
            int dayIndex,
            LocalDate planDate,
            String focus,
            String status,
            List<ItemVO> items
    ) {
    }

    public record ItemVO(
            Long exerciseId,
            String name,
            int sets,
            int reps,
            int restSec
    ) {
    }
}