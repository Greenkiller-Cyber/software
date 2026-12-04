package com.fitmate.admin.infrastructure.persistence;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 运营看板的查询结果。
 *
 * <p>八个数字来自八张表，用一条 SELECT 的子查询一次取回：管理端看板是低频请求，
 * 一次往返比八次好；但如果某张表涨到千万级，这里应改成定时物化。
 */
@Data
public class AdminOverviewView {

    private Long memberCount;

    private Long coachCount;

    private Long pendingAuditCount;

    private Long publishedTemplates;

    private Long totalSessions;

    private Long totalSets;

    private BigDecimal totalTonnage;

    private Long notificationCount;
}