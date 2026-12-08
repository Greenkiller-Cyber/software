package com.fitmate.coach.domain;

/**
 * 点评对象类型。
 *
 * <p>只允许两种：一次训练会话、一条计划。
 * 不提供"目标（GOAL）"或"人（MEMBER）"：前者是档案字段、改了没有历史可讲，
 * 后者会让"这条点评说的是哪次训练"永远说不清。
 */
public enum CommentTarget {

    /** 一次训练会话：可点到"这组深蹲离心太慢"这种级别。 */
    SESSION("训练"),

    /** 一条计划：适合"下周把推拉比调成 2:1"这种结构性建议。 */
    PLAN("计划");

    private final String label;

    CommentTarget(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /**
     * @throws IllegalArgumentException 类型非法（由请求校验兜底，这里防内部误用）
     */
    public static CommentTarget of(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("点评对象类型不能为空");
        }
        try {
            return valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("点评对象只能是 SESSION 或 PLAN");
        }
    }
}