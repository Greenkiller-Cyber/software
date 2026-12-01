package com.fitmate.plan.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 模板动作项持久化对象，对应 t_template_item。
 */
@Data
@TableName("t_template_item")
public class TemplateItemDO {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long templateId;

    private Integer dayIndex;

    private Integer orderNo;

    private Long exerciseId;

    private Integer sets;

    private Integer reps;

    private Integer restSec;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}