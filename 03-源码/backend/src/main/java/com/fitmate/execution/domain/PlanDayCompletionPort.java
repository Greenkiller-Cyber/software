package com.fitmate.execution.domain;

/**
 * 训练日完成回写端口。
 *
 * <p>为什么是端口而不是直接注入 `PlanRepository`：`execution` 与 `plan` 是两个一级模块，
 * ADR-008 规定跨模块调用只走 application / 端口，不允许 `execution` 直接依赖 `plan` 的仓储。
 * 这里定义"结束训练要把对应训练日标记为完成"这件事，由 `plan` 模块在 infrastructure 层实现。
 *
 * <p>实现必须是**幂等**的：重复结束同一会话（前端重试）不应改变任何东西。
 */
public interface PlanDayCompletionPort {

    /**
     * 把训练日标记为 DONE。
     *
     * @param planDayId 训练日 ID；自由训练（不关联计划）时为 null，调用方应跳过
     */
    void markDone(Long planDayId);
}