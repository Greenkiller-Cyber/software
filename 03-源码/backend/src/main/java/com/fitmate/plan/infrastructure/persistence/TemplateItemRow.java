package com.fitmate.plan.infrastructure.persistence;

import lombok.Data;

/**
 * 模板动作项的连表查询结果（带动作名）。
 *
 * <p>为什么不给 DO 加 name 字段：那是 exercise 表的列，
 * 混进 t_template_item 的映射对象后，一旦有人拿它做 update 就会写出脏 SQL。
 */
@Data
public class TemplateItemRow {

    private Integer dayIndex;

    private Integer orderNo;

    private Long exerciseId;

    private String exerciseName;

    private Integer sets;

    private Integer reps;

    private Integer restSec;
}