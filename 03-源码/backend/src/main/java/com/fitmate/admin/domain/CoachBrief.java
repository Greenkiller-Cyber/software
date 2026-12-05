package com.fitmate.admin.domain;

/**
 * 教练资质的审核视图（只读）。
 *
 * <p>与 {@link TemplateBrief} 同构：审核要看到"这个人是谁、干了几年、有什么证书"才敢放行，
 * 所以把决策需要的字段一起带出来。`coachId` 同时也是用户 ID（`t_coach.coach_id` 外键指向 `t_user.id`），
 * 通知作者时直接用它，不用再查一次。
 *
 * @param coachId        教练 ID（= 用户 ID）
 * @param realName       真实姓名
 * @param status         PENDING / ACTIVE / REJECTED / SUSPENDED
 * @param certifications 资质证明（文本或文件 URL）
 * @param years          从业年限
 * @param intro          简介
 * @param auditTaskId    关联的审核工单，未提交过时为 null
 */
public record CoachBrief(Long coachId, String realName, String status, String certifications,
                         int years, String intro, Long auditTaskId) {

    public boolean isActive() {
        return "ACTIVE".equals(status);
    }

    /** 已提交、还没出结果（有工单才算"审核中"，初始 PENDING 没有工单）。 */
    public boolean isUnderReview() {
        return "PENDING".equals(status) && auditTaskId != null;
    }

    /** 首次提交或被驳回后重提；ACTIVE / SUSPENDED 不允许再提交。 */
    public boolean canSubmit() {
        return "REJECTED".equals(status) || ("PENDING".equals(status) && auditTaskId == null);
    }

    /** 给管理端看的一行说明：3 年从业 · NSCA-CPT。 */
    public String subtitle() {
        String cert = certifications == null || certifications.isBlank() ? "未填证书" : certifications;
        return years + " 年从业 · " + cert;
    }
}