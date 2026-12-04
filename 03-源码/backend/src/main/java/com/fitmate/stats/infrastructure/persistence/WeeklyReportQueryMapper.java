package com.fitmate.stats.infrastructure.persistence;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;

/**
 * 周报补充查询 SQL。
 *
 * <p>肌群分布必须从明细 `t_set_record` 关联 `t_exercise` 取 —— 日聚合表没有肌群维度。
 * 只扫一周的量（单用户几百行），走 `idx_member_started` 与主键关联，成本可接受。
 */
@Mapper
public interface WeeklyReportQueryMapper {

    @Select("""
            SELECT e.muscle_group AS muscle,
                   COALESCE(SUM(sr.weight_kg * sr.reps), 0) AS tonnage,
                   COUNT(*) AS sets
              FROM t_set_record sr
              JOIN t_workout_session s ON s.id = sr.session_id
              JOIN t_exercise e ON e.id = sr.exercise_id
             WHERE s.member_id = #{memberId}
               AND s.status = 'FINISHED'
               AND s.started_at >= #{from}
               AND s.started_at < DATE_ADD(#{to}, INTERVAL 1 DAY)
             GROUP BY e.muscle_group
             ORDER BY tonnage DESC
            """)
    List<MuscleShareView> muscleShares(@Param("memberId") Long memberId,
                                       @Param("from") LocalDate from,
                                       @Param("to") LocalDate to);

    @Select("""
            SELECT COUNT(*) AS planned,
                   COALESCE(SUM(CASE WHEN d.status = 'DONE' THEN 1 ELSE 0 END), 0) AS done
              FROM t_plan_day d
              JOIN t_plan p ON p.id = d.plan_id
             WHERE p.member_id = #{memberId}
               AND p.deleted = 0
               AND d.plan_date BETWEEN #{from} AND #{to}
            """)
    ProgressView planProgress(@Param("memberId") Long memberId,
                              @Param("from") LocalDate from,
                              @Param("to") LocalDate to);
}