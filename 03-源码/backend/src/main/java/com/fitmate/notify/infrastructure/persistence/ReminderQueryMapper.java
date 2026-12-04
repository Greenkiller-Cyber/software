package com.fitmate.notify.infrastructure.persistence;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;

/**
 * 训练提醒的查询 SQL。
 *
 * <p>必须放在顶层接口，才能被 `@MapperScan` 扫到（嵌套在实现类里的 `@Mapper` 不会注册）。
 */
@Mapper
public interface ReminderQueryMapper {

    /**
     * 有进行中计划、但今天没有已结束会话的会员。
     *
     * <p>`status = 'FINISHED'` 才算练过：开了会话又放弃（ABANDONED）不该被当成完成，
     * 否则"点一下开始就算练了"会让人钻空子躲提醒。
     */
    @Select("""
            SELECT DISTINCT p.member_id
              FROM t_plan p
             WHERE p.status = 'ACTIVE'
               AND p.deleted = 0
               AND NOT EXISTS (SELECT 1
                                 FROM t_workout_session s
                                WHERE s.member_id = p.member_id
                                  AND s.status = 'FINISHED'
                                  AND DATE(s.started_at) = #{date})
            """)
    List<Long> membersToRemind(@Param("date") LocalDate date);

    @Select("""
            SELECT COUNT(1)
              FROM t_notification
             WHERE user_id = #{memberId}
               AND type = 'REMINDER'
               AND DATE(created_at) = #{date}
            """)
    int countRemindedOn(@Param("memberId") Long memberId, @Param("date") LocalDate date);
}