package com.fitmate.notify.domain;

/**
 * 通知类型，对应 t_notification.type。
 *
 * <p>用字符串而不是枚举列：新增类型（如活动推送）不需要改表结构。
 * 但代码里保留枚举，避免到处写裸字符串。
 */
public enum NotificationType {
    REMINDER,
    REPORT,
    AUDIT,
    COMMENT,
    /** 徽章获得（FR-27）：奖励类通知，与训练报告分开，前端可单独配图标。 */
    BADGE,

    /** 带训 / 答疑申请的流转（FR-20）：接单、完成、撤回，收件人见载荷里的 userId。 */
    REQUEST
}