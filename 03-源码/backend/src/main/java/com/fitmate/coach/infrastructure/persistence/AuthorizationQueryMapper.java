package com.fitmate.coach.infrastructure.persistence;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 会员授权列表 SQL。
 *
 * <p>一条 JOIN 取回教练姓名，避免前端拿到 coachId 后逐条再查。
 */
@Mapper
public interface AuthorizationQueryMapper {

    @Select("""
            SELECT a.id, a.coach_id AS coachId, c.real_name AS coachName,
                   a.scope, a.expire_at AS expireAt, a.status, a.revoked_at AS revokedAt
              FROM t_coach_authorization a
              JOIN t_coach c ON c.coach_id = a.coach_id
             WHERE a.member_id = #{memberId}
             ORDER BY a.created_at DESC
            """)
    List<MemberAuthorizationViewDO> listByMember(@Param("memberId") Long memberId);
}