package com.fitmate.admin.infrastructure.persistence;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 模板状态 SQL（审核模块专用）。
 *
 * <p>单独成接口而不是嵌在实现类里：MyBatis 的 MapperScan 只扫包内顶层接口，
 * 嵌套接口不会被注册成 Bean。
 */
@Mapper
public interface TemplateReviewMapper {

    @Select("""
            SELECT id, owner_id AS ownerId, status, version, name, goal,
                   days_per_week AS daysPerWeek
              FROM t_template
             WHERE id = #{templateId}
               AND deleted = 0
            """)
    TemplateBriefView findBrief(@Param("templateId") Long templateId);

    @Select("""
            <script>
            SELECT id, owner_id AS ownerId, status, version, name, goal,
                   days_per_week AS daysPerWeek
              FROM t_template
             WHERE deleted = 0
             <if test="ownerId != null"> AND owner_id = #{ownerId} </if>
             ORDER BY id DESC
            </script>
            """)
    java.util.List<TemplateBriefView> listByOwner(@Param("ownerId") Long ownerId);

    @Update("""
            UPDATE t_template
               SET status = 'PENDING',
                   audit_task_id = #{auditTaskId}
             WHERE id = #{templateId}
               AND deleted = 0
            """)
    int markPending(@Param("templateId") Long templateId, @Param("auditTaskId") Long auditTaskId);

    @Update("""
            UPDATE t_template
               SET status = 'PUBLISHED',
                   published_at = NOW()
             WHERE id = #{templateId}
               AND deleted = 0
            """)
    int publish(@Param("templateId") Long templateId);

    @Update("""
            UPDATE t_template
               SET status = 'REJECTED'
             WHERE id = #{templateId}
               AND deleted = 0
            """)
    int reject(@Param("templateId") Long templateId);

    @Update("""
            UPDATE t_template
               SET version = version + 1
             WHERE id = #{templateId}
               AND deleted = 0
            """)
    int bumpVersion(@Param("templateId") Long templateId);

    /**
     * 下架：条件里带 `status = 'PUBLISHED'`，影响行数为 0 就说明状态已经变了（并发下架 / 本来就是草稿）。
     */
    @Update("""
            UPDATE t_template
               SET status = 'OFFLINE'
             WHERE id = #{templateId}
               AND status = 'PUBLISHED'
               AND deleted = 0
            """)
    int offline(@Param("templateId") Long templateId);
}