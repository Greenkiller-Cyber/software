package com.fitmate.coach.domain;

/**
 * 申请状态机（FR-20）。
 *
 * <pre>
 *   PENDING ──接单──→ ACCEPTED ──完成──→ COMPLETED
 *      │                  │
 *      └──学员撤回──→ CANCELLED ←──学员撤回──┘
 * </pre>
 *
 * <p>终态（COMPLETED / CANCELLED）不可再流转。每次流转都用带条件的 UPDATE
 * （`WHERE status = 期望值`）实现，并发下只有一个人能成功 —— 不靠"先查后写"。
 */
public enum RequestStatus {

    PENDING("待接单"),

    ACCEPTED("已接单"),

    COMPLETED("已完成"),

    CANCELLED("已取消");

    private final String label;

    RequestStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public boolean terminal() {
        return this == COMPLETED || this == CANCELLED;
    }
}