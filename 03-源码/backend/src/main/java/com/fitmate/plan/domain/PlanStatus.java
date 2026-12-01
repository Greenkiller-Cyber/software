package com.fitmate.plan.domain;

/**
 * 计划生命周期：生成即 ACTIVE；中途放弃置 ABORTED；周期走完置 COMPLETED。
 *
 * <p>同一用户只允许一个 ACTIVE 计划，由数据库生成列唯一索引 `uk_active_plan` 兜底
 * （应用层先查一次是为了给出友好提示，真正的一致性靠索引）。
 */
public enum PlanStatus {
    DRAFT,
    ACTIVE,
    COMPLETED,
    ABORTED
}