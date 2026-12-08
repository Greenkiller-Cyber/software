package com.fitmate.plan.domain;

import java.util.List;
import java.util.Optional;

/**
 * 计划仓储端口。
 */
public interface PlanRepository {

    Optional<Plan> findActiveByMember(Long memberId);

    Optional<Plan> findById(Long planId);

    /**
     * 新建计划：计划头与训练日必须同事务写入，避免出现"有计划没有训练日"的半成品。
     *
     * @return 带数据库生成 ID 的计划
     */
    Plan create(Plan plan, List<PlanDay> days);

    List<PlanDay> findDays(Long planId);

    /** 放弃计划：仅允许 ACTIVE → ABORTED */
    void markAborted(Long planId);

    void updateStatus(Long planId, PlanStatus status);

    /**
     * 覆盖计划快照（动作替换后调用）。
     *
     * <p>快照是计划结构的唯一真相，所以"替换动作"必须先改快照 —— 只改渲染结果不改快照，
     * 下次读计划又变回原样。
     */
    void updateSnapshot(Long planId, String snapshotJson);

    /**
     * 更新指定 dayIndex 在**所有周**的展示重点。
     *
     * <p>训练重点（focus）取自当天前两个动作名：替换动作后若不同步，列表里会出现
     * "深蹲 · 腿举"但实际动作已经是"腿屈伸"的矛盾显示。
     */
    void updateDayFocus(Long planId, int dayIndex, String focus);
}