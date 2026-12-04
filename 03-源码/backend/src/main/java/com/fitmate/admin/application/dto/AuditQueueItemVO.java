package com.fitmate.admin.application.dto;

import com.fitmate.admin.domain.AuditTask;
import com.fitmate.admin.domain.TemplateBrief;

import java.time.LocalDateTime;

/**
 * 待审队列里给管理员看的一条：工单 + 对象摘要。
 *
 * <p>管理端要判断"这个模板该不该上架"，只看工单号没法判断，
 * 所以把模板名、目标、每周天数一起带出来 —— 一次请求拿到能决策的信息，
 * 而不是前端再发 N 个请求。
 *
 * @param taskId       工单 ID
 * @param targetType   审核对象类型
 * @param targetId     对象 ID
 * @param title        对象标题（模板名）
 * @param subtitle     对象副标题（目标 / 每周天数）
 * @param version      对象版本号
 * @param submittedAt  提交时间
 * @param status       工单状态
 * @param comment      审核意见
 * @param decidedAt    处理时间
 */
public record AuditQueueItemVO(Long taskId,
                               String targetType,
                               Long targetId,
                               String title,
                               String subtitle,
                               Integer version,
                               LocalDateTime submittedAt,
                               String status,
                               String comment,
                               LocalDateTime decidedAt) {

    public static AuditQueueItemVO of(AuditTask task, String title, String subtitle, Integer version) {
        return new AuditQueueItemVO(task.id(), task.targetType().name(), task.targetId(),
                title, subtitle, version, task.submittedAt(), task.status().name(),
                task.comment(), task.decidedAt());
    }

    /** 模板数据缺失时的兜底（模板被删但工单还在）。 */
    public static AuditQueueItemVO missingTarget(AuditTask task) {
        return of(task, "（对象已不存在）", "—", null);
    }
}