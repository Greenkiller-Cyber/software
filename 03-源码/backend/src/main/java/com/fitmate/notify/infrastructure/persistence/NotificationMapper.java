package com.fitmate.notify.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 通知 Mapper。
 *
 * <p>已读标记用显式 UPDATE 而不是 `updateById`：更新条件里必须带 `user_id`，
 * 否则"先查再改"的两步之间就可能被别人插进来（也防止把别人的通知标成已读）。
 */
@Mapper
public interface NotificationMapper extends BaseMapper<NotificationDO> {

    @Update("""
            UPDATE t_notification
               SET read_at = NOW()
             WHERE id = #{id}
               AND user_id = #{userId}
               AND read_at IS NULL
            """)
    int markRead(@Param("userId") Long userId, @Param("id") Long id);

    @Update("""
            UPDATE t_notification
               SET read_at = NOW()
             WHERE user_id = #{userId}
               AND read_at IS NULL
            """)
    int markAllRead(@Param("userId") Long userId);
}