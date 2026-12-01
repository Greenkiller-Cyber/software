package com.fitmate.plan.application;

import java.util.List;

/**
 * `t_plan.snapshot_json` 的结构定义。
 *
 * <p>单独定义成记录类而不是拼字符串：序列化/反序列化都用同一份类型，
 * 字段改名时编译器会报错，而不是等到线上读快照时才 500。
 */
public record Snapshot(List<DaySnap> days) {

    /**
     * @param dayIndex 第几练（1 起），对应 PlanDay.dayIndex
     * @param focus    训练重点（前两个动作名拼接）
     */
    public record DaySnap(int dayIndex, String focus, List<ItemSnap> items) {
    }

    public record ItemSnap(Long exerciseId, String name, int sets, int reps, int restSec) {
    }
}