package com.fitmate.coach.infrastructure.persistence;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;

/**
 * "我的学员"读模型 Mapper。
 *
 * <p>两个子查询而不是 LEFT JOIN 聚合：每个学员在 t_daily_stat 里行数不定，
 * JOIN 后还要 GROUP BY，且 `last_train_date` 与 `tonnage_7d` 的过滤条件不同（一个全期、一个近 7 天），
 * 用子查询更直白，也能各自命中 `(member_id, stat_date)` 主键。
 */
@Mapper
public interface CoachMemberMapper {

    @Select("""
            SELECT a.member_id                                              AS member_id,
                   u.nickname                                               AS nickname,
                   a.scope                                                  AS scope,
                   a.expire_at                                              AS expire_at,
                   (SELECT MAX(d.stat_date)
                      FROM t_daily_stat d
                     WHERE d.member_id = a.member_id)                        AS last_train_date,
                   COALESCE((SELECT SUM(d.tonnage)
                               FROM t_daily_stat d
                              WHERE d.member_id = a.member_id
                                AND d.stat_date >= #{from}), 0)                 AS tonnage7d
              FROM t_coach_authorization a
              JOIN t_user u ON u.id = a.member_id
             WHERE a.coach_id = #{coachId}
               AND a.status = 'ACTIVE'
               AND a.expire_at > NOW()
             ORDER BY a.expire_at DESC, a.member_id
            """)
    List<CoachMemberView> findMembers(@Param("coachId") Long coachId, @Param("from") LocalDate from);
}