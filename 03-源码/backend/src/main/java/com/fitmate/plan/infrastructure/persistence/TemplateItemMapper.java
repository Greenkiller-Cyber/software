package com.fitmate.plan.infrastructure.persistence;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 模板动作项 Mapper。
 *
 * <p>这里不用 MyBatis-Plus 的 BaseMapper：查询需要连 t_exercise 取动作名，
 * 属于"跨聚合的读模型"，用显式 SQL 比塞 begin/end 更清楚。
 */
@Mapper
public interface TemplateItemMapper {

    @Select("""
            SELECT ti.day_index     AS day_index,
                   ti.order_no      AS order_no,
                   ti.exercise_id   AS exercise_id,
                   e.name           AS exercise_name,
                   ti.sets          AS sets,
                   ti.reps          AS reps,
                   ti.rest_sec      AS rest_sec
              FROM t_template_item ti
              JOIN t_exercise e ON e.id = ti.exercise_id
             WHERE ti.template_id = #{templateId}
             ORDER BY ti.day_index, ti.order_no
            """)
    List<TemplateItemRow> findRows(@Param("templateId") Long templateId);

    /**
     * 插入一条动作项。
     *
     * <p>逐条参数而不是传领域记录：MyBatis 的属性访问基于 getter，
     * record 只有 {@code dayIndex()} 这类访问器，直接传 record 在部分版本上取不到值。
     */
    @Insert("""
            INSERT INTO t_template_item
                (template_id, day_index, order_no, exercise_id, sets, reps, rest_sec)
            VALUES
                (#{templateId}, #{dayIndex}, #{orderNo}, #{exerciseId}, #{sets}, #{reps}, #{restSec})
            """)
    void insertOne(@Param("templateId") Long templateId,
                   @Param("dayIndex") int dayIndex,
                   @Param("orderNo") int orderNo,
                   @Param("exerciseId") Long exerciseId,
                   @Param("sets") int sets,
                   @Param("reps") int reps,
                   @Param("restSec") int restSec);

    @Delete("DELETE FROM t_template_item WHERE template_id = #{templateId}")
    void deleteByTemplateId(@Param("templateId") Long templateId);

    @Select("SELECT COUNT(*) FROM t_template_item WHERE template_id = #{templateId}")
    int countByTemplateId(@Param("templateId") Long templateId);
}