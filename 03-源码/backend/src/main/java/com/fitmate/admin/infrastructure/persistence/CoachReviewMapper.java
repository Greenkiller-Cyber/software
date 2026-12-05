package com.fitmate.admin.infrastructure.persistence;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 教练资质 SQL（审核模块专用）。
 */
@Mapper
public interface CoachReviewMapper {

    @Select("""
            SELECT coach_id AS coachId, real_name AS realName, status, certifications,
                   years, intro, audit_task_id AS auditTaskId
              FROM t_coach
             WHERE coach_id = #{coachId}
               AND deleted = 0
            """)
    CoachReviewView findBrief(@Param("coachId") Long coachId);

    /**
     * 提交资质：条件里带状态，避免"通过后又被一次重提改回 PENDING"。
     * 允许从初始 PENDING（无工单）或 REJECTED 提交。
     */
    @Update("""
            UPDATE t_coach
               SET certifications = #{certifications},
                   years = #{years},
                   intro = #{intro},
                   status = 'PENDING',
                   audit_task_id = #{auditTaskId}
             WHERE coach_id = #{coachId}
               AND status IN ('PENDING', 'REJECTED')
               AND deleted = 0
            """)
    int submit(@Param("coachId") Long coachId,
               @Param("auditTaskId") Long auditTaskId,
               @Param("certifications") String certifications,
               @Param("years") int years,
               @Param("intro") String intro);

    @Update("""
            UPDATE t_coach
               SET status = 'ACTIVE'
             WHERE coach_id = #{coachId}
               AND status = 'PENDING'
               AND deleted = 0
            """)
    int approve(@Param("coachId") Long coachId);

    @Update("""
            UPDATE t_coach
               SET status = 'REJECTED'
             WHERE coach_id = #{coachId}
               AND status = 'PENDING'
               AND deleted = 0
            """)
    int reject(@Param("coachId") Long coachId);
}