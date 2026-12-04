package com.fitmate.admin.domain;

import java.math.BigDecimal;

/**
 * 运营看板数据（聚合，脱敏）。
 *
 * <p>管理员只看得到**规模与分布**，看不到任何人的训练明细 —— 这是 §4.8 隐私合规的要求，
 * 也是"角色可见范围"在数据层面的体现（ADR-009 同一套原则）。
 *
 * @param memberCount        注册会员数
 * @param coachCount         教练数
 * @param pendingAuditCount  待审工单数
 * @param publishedTemplates 已上架模板数
 * @param totalSessions      累计训练场次
 * @param totalSets          累计训练组数
 * @param totalTonnage       累计容量（kg）
 * @param notificationCount  站内信条数
 */
public record AdminOverview(long memberCount,
                            long coachCount,
                            long pendingAuditCount,
                            long publishedTemplates,
                            long totalSessions,
                            long totalSets,
                            BigDecimal totalTonnage,
                            long notificationCount) {
}