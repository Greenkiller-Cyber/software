package com.fitmate.admin.infrastructure.persistence;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

/**
 * 运营看板 SQL。
 *
 * <p>只做 COUNT / SUM 聚合，不返回任何用户级明细 —— 管理员看得到规模，看不到具体谁练了什么。
 */
@Mapper
public interface AdminOverviewMapper {

    @Select("""
            SELECT
              (SELECT COUNT(*) FROM t_user WHERE role = 'MEMBER' AND deleted = 0)          AS memberCount,
              (SELECT COUNT(*) FROM t_user WHERE role = 'COACH'  AND deleted = 0)          AS coachCount,
              (SELECT COUNT(*) FROM t_audit_task WHERE status = 'PENDING')                 AS pendingAuditCount,
              (SELECT COUNT(*) FROM t_template WHERE status = 'PUBLISHED' AND deleted = 0) AS publishedTemplates,
              (SELECT COUNT(*) FROM t_workout_session WHERE status = 'FINISHED')           AS totalSessions,
              (SELECT COUNT(*) FROM t_set_record)                                          AS totalSets,
              (SELECT COALESCE(SUM(tonnage), 0) FROM t_daily_stat)                         AS totalTonnage,
              (SELECT COUNT(*) FROM t_notification)                                        AS notificationCount
            """)
    AdminOverviewView load();
}