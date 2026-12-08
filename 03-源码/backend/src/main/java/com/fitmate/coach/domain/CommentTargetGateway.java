package com.fitmate.coach.domain;

/**
 * 点评对象归属校验端口。
 *
 * <p>为什么要单独一个端口：`coach` 模块不该知道 `t_workout_session` / `t_plan` 的结构 ——
 * 它们分别属于 execution 与 plan 模块。只问一句"这个对象是这个学员的吗"，
 * 由 infrastructure 用 SQL 回答，模块之间就不会互相 import。
 */
public interface CommentTargetGateway {

    /**
     * @return true 表示该对象存在且属于该学员
     */
    boolean belongsTo(Long memberId, CommentTarget targetType, Long targetId);
}