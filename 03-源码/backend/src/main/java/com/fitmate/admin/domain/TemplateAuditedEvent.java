package com.fitmate.admin.domain;

import com.fitmate.common.event.DomainEvent;

import java.time.LocalDateTime;

/**
 * 模板审核已出结果事件（`notify.audit.result`）。
 *
 * <p>为什么用事件而不是在 `AuditService` 里直接写通知：
 * <ol>
 *   <li>**审核的事务里只该有审核**。写通知多一次插入，失败会把整个决策回滚 —— 管理员点了通过却报错，
 *       这在演示时最难解释；</li>
 *   <li>通知属于"结果被谁关心"的问题，将来可能加邮件/短信，事件定义不用改（ADR-007 的论点）；</li>
 *   <li>事件与决策同一事务落 `t_outbox`，语义等价于"决定成功就一定会有通知"，只是延迟几秒。</li>
 * </ol>
 *
 * <p>幂等键 `AUDIT:任务号:v1`：同一张工单只会产生一次决定，重复投递由消费日志拦下。
 */
public record TemplateAuditedEvent(
        String eventId,
        Long taskId,
        Long templateId,
        Long ownerId,
        boolean approved,
        String comment,
        LocalDateTime decidedAt
) implements DomainEvent {

    public static final String TYPE = "notify.audit.result";

    public static TemplateAuditedEvent of(AuditTask task, Long ownerId, String comment) {
        boolean approved = task.status() == AuditStatus.APPROVED;
        return new TemplateAuditedEvent(
                "AUDIT:" + task.id() + ":v1",
                task.id(),
                task.targetId(),
                ownerId,
                approved,
                comment,
                task.decidedAt() == null ? LocalDateTime.now() : task.decidedAt()
        );
    }

    @Override
    public String type() {
        return TYPE;
    }
}