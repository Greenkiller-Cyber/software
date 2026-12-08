package com.fitmate.coach.infrastructure.persistence;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 点评对象的归属查询。
 *
 * <p>两条 SQL 分开而不是拼动态表名：表名虽然来自枚举白名单、拼起来安全，
 * 但拼出来的 SQL 只有运行时才看得见，排查时更难。
 */
@Mapper
public interface CommentTargetMapper {

    @Select("""
            SELECT COUNT(*)
              FROM t_workout_session
             WHERE id = #{targetId}
               AND member_id = #{memberId}
            """)
    int countSessionOwned(@Param("memberId") Long memberId, @Param("targetId") Long targetId);

    @Select("""
            SELECT COUNT(*)
              FROM t_plan
             WHERE id = #{targetId}
               AND member_id = #{memberId}
               AND deleted = 0
            """)
    int countPlanOwned(@Param("memberId") Long memberId, @Param("targetId") Long targetId);
}