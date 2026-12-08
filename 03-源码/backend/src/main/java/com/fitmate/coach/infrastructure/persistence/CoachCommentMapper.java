package com.fitmate.coach.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 点评 Mapper。
 *
 * <p>两个列表查询都 JOIN 了 t_user / t_coach 取展示名：
 * 点评列表必然要显示"谁说的、说给谁"，与其让上层再查两次用户，不如一次 JOIN 拿全。
 * 教练名优先用 t_coach.real_name（学员认的是真名），没有档案时退回昵称。
 */
@Mapper
public interface CoachCommentMapper extends BaseMapper<CoachCommentDO> {

    @Select("""
            SELECT c.id            AS id,
                   c.coach_id      AS coach_id,
                   COALESCE(NULLIF(co.real_name, ''), cu.nickname) AS coach_name,
                   c.member_id     AS member_id,
                   mu.nickname     AS member_name,
                   c.target_type   AS target_type,
                   c.target_id     AS target_id,
                   c.rating        AS rating,
                   c.content       AS content,
                   c.created_at    AS created_at
              FROM t_coach_comment c
              JOIN t_user mu ON mu.id = c.member_id
              JOIN t_user cu ON cu.id = c.coach_id
              LEFT JOIN t_coach co ON co.coach_id = c.coach_id
             WHERE c.member_id = #{memberId}
             ORDER BY c.created_at DESC, c.id DESC
             LIMIT #{limit}
            """)
    List<CoachCommentRow> listByMember(@Param("memberId") Long memberId, @Param("limit") int limit);

    @Select("""
            SELECT c.id            AS id,
                   c.coach_id      AS coach_id,
                   COALESCE(NULLIF(co.real_name, ''), cu.nickname) AS coach_name,
                   c.member_id     AS member_id,
                   mu.nickname     AS member_name,
                   c.target_type   AS target_type,
                   c.target_id     AS target_id,
                   c.rating        AS rating,
                   c.content       AS content,
                   c.created_at    AS created_at
              FROM t_coach_comment c
              JOIN t_user mu ON mu.id = c.member_id
              JOIN t_user cu ON cu.id = c.coach_id
              LEFT JOIN t_coach co ON co.coach_id = c.coach_id
             WHERE c.coach_id = #{coachId}
               AND c.member_id = #{memberId}
             ORDER BY c.created_at DESC, c.id DESC
             LIMIT #{limit}
            """)
    List<CoachCommentRow> listByCoachAndMember(@Param("coachId") Long coachId,
                                               @Param("memberId") Long memberId,
                                               @Param("limit") int limit);

    @Select("""
            SELECT COUNT(*)
              FROM t_coach_comment
             WHERE coach_id = #{coachId}
               AND target_type = #{targetType}
               AND target_id = #{targetId}
            """)
    int countByCoachAndTarget(@Param("coachId") Long coachId,
                              @Param("targetType") String targetType,
                              @Param("targetId") Long targetId);
}