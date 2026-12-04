package com.fitmate.admin.application.dto;

import com.fitmate.admin.domain.AuditTask;

import java.time.LocalDateTime;

/**
 * 待审队列的一条记录。
 *
 * @param id          工单 ID
 * @param targetType  TEMPLATE / COACH
 * @param targetId    对象 ID
 * @param status      工单状态
 * @param submittedAt 提交时间
 * @param comment     审核意见（已处理时有值）
 * @param decidedAt   处理时间
 */
public record AuditTaskVO(Long id,
                          String targetType,
                          Long targetId,
                          String status,
                          LocalDateTime submittedAt,
                          String comment,
                          LocalDateTime decidedAt) {

    public static AuditTaskVO from(AuditTask task) {
        return new AuditTaskVO(task.id(), task.targetType().name(), task.targetId(),
                task.status().name(), task.submittedAt(), task.comment(), task.decidedAt());
    }
}