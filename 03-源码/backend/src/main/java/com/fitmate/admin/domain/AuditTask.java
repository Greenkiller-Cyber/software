package com.fitmate.admin.domain;

import java.time.LocalDateTime;

/**
 * 审核工单。
 *
 * <p>纯领域对象，不带任何框架注解。`decide` 返回新实例而不是修改自身，
 * 这样"处理前"和"处理后"两份状态可以同时存在，调用方不会因为共享引用看到半改完的对象。
 *
 * @param id          工单 ID
 * @param targetType  审核对象类型
 * @param targetId    对象 ID（模板 ID / 教练 ID）
 * @param status      当前状态
 * @param reviewerId  审核人，未处理时为 null
 * @param comment     审核意见，驳回时必填
 * @param submittedAt 提交时间
 * @param decidedAt   处理时间，未处理时为 null
 */
public record AuditTask(Long id,
                        AuditTargetType targetType,
                        Long targetId,
                        AuditStatus status,
                        Long reviewerId,
                        String comment,
                        LocalDateTime submittedAt,
                        LocalDateTime decidedAt) {

    public static AuditTask pending(AuditTargetType type, Long targetId, LocalDateTime submittedAt) {
        return new AuditTask(null, type, targetId, AuditStatus.PENDING, null, null, submittedAt, null);
    }

    public boolean isPending() {
        return status == AuditStatus.PENDING;
    }

    /**
     * 处理工单：通过或驳回。
     *
     * @param approved   true = 通过
     * @param reviewerId 管理员 ID
     * @param comment    意见，驳回时由调用方保证非空
     * @param now        处理时间
     */
    public AuditTask decide(boolean approved, Long reviewerId, String comment, LocalDateTime now) {
        return new AuditTask(id, targetType, targetId,
                approved ? AuditStatus.APPROVED : AuditStatus.REJECTED,
                reviewerId, comment, submittedAt, now);
    }
}