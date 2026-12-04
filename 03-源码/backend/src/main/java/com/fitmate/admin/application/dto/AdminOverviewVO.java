package com.fitmate.admin.application.dto;

import com.fitmate.admin.domain.AdminOverview;

import java.math.BigDecimal;

/**
 * 运营看板响应。字段与 {@link AdminOverview} 一一对应，单独一层是为了让接口契约不随领域对象改动而变。
 */
public record AdminOverviewVO(long memberCount,
                              long coachCount,
                              long pendingAuditCount,
                              long publishedTemplates,
                              long totalSessions,
                              long totalSets,
                              BigDecimal totalTonnage,
                              long notificationCount) {

    public static AdminOverviewVO from(AdminOverview o) {
        return new AdminOverviewVO(o.memberCount(), o.coachCount(), o.pendingAuditCount(),
                o.publishedTemplates(), o.totalSessions(), o.totalSets(), o.totalTonnage(),
                o.notificationCount());
    }
}