package com.fitmate.coach.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 申请 Mapper：流转用带条件的 UPDATE，避免"先查后写"的并发窗口。
 */
@Mapper
public interface CoachRequestMapper extends BaseMapper<CoachRequestDO> {

    @Update("""
            UPDATE t_coach_request
               SET status = #{next},
                   reply = #{reply},
                   decided_at = #{decidedAt},
                   finished_at = #{finishedAt}
             WHERE id = #{id} AND status = #{expected}
            """)
    int updateStatus(@Param("id") Long id,
                     @Param("expected") String expected,
                     @Param("next") String next,
                     @Param("reply") String reply,
                     @Param("decidedAt") java.time.LocalDateTime decidedAt,
                     @Param("finishedAt") java.time.LocalDateTime finishedAt);

    @Select("SELECT COUNT(*) FROM t_coach_request WHERE member_id = #{memberId} AND status = 'PENDING'")
    int countPending(@Param("memberId") Long memberId);

    @Select("""
            SELECT COUNT(*)
              FROM t_coach_authorization
             WHERE member_id = #{memberId} AND coach_id = #{coachId} AND status = 'ACTIVE'
            """)
    int countActiveAuthorization(@Param("memberId") Long memberId, @Param("coachId") Long coachId);
}