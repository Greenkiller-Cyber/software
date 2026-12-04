package com.fitmate.admin.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

/**
 * 审核工单 Mapper。
 *
 * <p>`decide` 用条件更新（`WHERE status = 'PENDING'`）而不是 updateById：
 * 两个管理员同时点"通过"，第二次必须失败（返回 0 行），否则会重复改模板状态、
 * 重复 +1 版本号。先查后改在这里有竞态窗口。
 */
@Mapper
public interface AuditTaskMapper extends BaseMapper<AuditTaskDO> {

    @Update("""
            UPDATE t_audit_task
               SET status = #{status},
                   reviewer_id = #{reviewerId},
                   comment = #{comment},
                   decided_at = #{decidedAt},
                   version = version + 1
             WHERE id = #{id}
               AND status = 'PENDING'
            """)
    int decide(@Param("id") Long id,
               @Param("status") String status,
               @Param("reviewerId") Long reviewerId,
               @Param("comment") String comment,
               @Param("decidedAt") LocalDateTime decidedAt);
}