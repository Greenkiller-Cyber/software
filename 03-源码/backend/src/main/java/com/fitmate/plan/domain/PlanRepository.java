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
}