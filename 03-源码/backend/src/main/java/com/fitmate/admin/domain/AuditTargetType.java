package com.fitmate.admin.domain;

/**
 * 审核对象类型。与 t_audit_task.target_type 的枚举保持一致。
 *
 * <p>模板与教练资质走同一张工单表：审核动作（排队、通过、驳回、留意见）完全一样，
 * 差别只在"通过之后改哪张表的状态"。共用工单表省掉一套重复的队列表。
 */
public enum AuditTargetType {

    /** 训练模板上架 */
    TEMPLATE,
    /** 教练资质入驻 */
    COACH;

    public static AuditTargetType of(String value) {
        return value == null ? TEMPLATE : AuditTargetType.valueOf(value);
    }
}