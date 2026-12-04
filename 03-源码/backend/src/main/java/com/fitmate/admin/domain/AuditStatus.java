package com.fitmate.admin.domain;

/**
 * 审核工单状态。
 *
 * <p>只有 PENDING 可以被处理；已处理的工单再处理一次应当冲突而不是覆盖，
 * 这一条由仓储的条件更新（WHERE status = 'PENDING'）保证，不靠先查后改。
 */
public enum AuditStatus {

    /** 待审 */
    PENDING,
    /** 通过 */
    APPROVED,
    /** 驳回 */
    REJECTED;

    public static AuditStatus of(String value) {
        return value == null ? PENDING : AuditStatus.valueOf(value);
    }
}