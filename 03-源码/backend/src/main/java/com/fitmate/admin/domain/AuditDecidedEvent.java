package com.fitmate.admin.domain;

import com.fitmate.common.event.DomainEvent;

import java.time.LocalDateTime;

/**
 * 审核已出结果事件（`notify.audit.result`）。
 *
 * <p>一个事件承载两种审核对象（模板、教练资质）：消费者只关心"谁被审了、结果如何"，
 * 文案按 `targetType` 分派即可。不拆成两个事件类型，是因为它们的投递、幂等、重试语义完全一样，
 * 拆开只会让路由表变长。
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
 *
 * @param targetType TEMPLATE / COACH
 * @param ownerId    通知接收人：模板作者，或教练本人（`t_coach.coach_id` 即用户 ID）
 */
public record AuditDecidedEvent(
        String eventId,
        Long taskId,
        String targetType,
        Long targetId,
        Long ownerId,
        boolean approved,
        String comment,
        LocalDateTime decidedAt
) implements DomainEvent {

    public static final String TYPE = "notify.audit.result";

    public static AuditDecidedEvent of(AuditTask task, Long ownerId, String comment) {
        return new AuditDecidedEvent(
                "AUDIT:" + task.id() + ":v1",
                task.id(),
                task.targetType().name(),
                task.targetId(),
                ownerId,
                task.status() == AuditStatus.APPROVED,
                comment,
                task.decidedAt() == null ? LocalDateTime.now() : task.decidedAt()
        );
    }

    @Override
    public String type() {
        return TYPE;
    }

    public boolean isCoachQualification() {
        return "COACH".equals(targetType);
    }
}