package com.fitmate.admin.domain;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 审核工单仓储端口。
 *
 * <p>`decide` 刻意返回"影响行数"而不是 void：条件更新（WHERE status='PENDING'）命中 0 行
 * 说明工单已被别人处理过，调用方据此返回 409。这比"先查状态再更新"少一次竞态窗口。
 */
public interface AuditTaskRepository {

    Optional<AuditTask> findById(Long id);

    /** 待审队列，按提交时间正序：先来的先审。 */
    List<AuditTask> listByStatus(AuditStatus status, int limit);

    /** 同一对象是否已有待审工单，防止重复提交。 */
    Optional<AuditTask> findPendingByTarget(AuditTargetType type, Long targetId);

    /** 新建工单，返回带主键的对象。 */
    AuditTask create(AuditTask task);

    /**
     * 条件更新工单状态。
     *
     * @return 影响行数：1 = 成功；0 = 工单不存在或已被处理
     */
    int decide(Long id, AuditStatus status, Long reviewerId, String comment, LocalDateTime decidedAt);
}