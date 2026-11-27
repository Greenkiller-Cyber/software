package com.fitmate.execution.domain;

/**
 * 训练会话状态。只允许 ONGOING → FINISHED / ABANDONED 的单向迁移。
 */
public enum SessionStatus {
    ONGOING,
    FINISHED,
    ABANDONED
}