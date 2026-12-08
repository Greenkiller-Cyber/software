package com.fitmate.coach.domain;

/**
 * 申请类型（FR-20）。带训要日期，答疑不需要 —— 这是唯一的类型差异，不拆成两张表。
 */
public enum RequestType {

    TRAINING("带训预约"),

    QA("答疑");

    private final String label;

    RequestType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}