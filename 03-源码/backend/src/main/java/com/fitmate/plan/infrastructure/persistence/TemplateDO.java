package com.fitmate.plan.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 模板持久化对象，对应 t_template。
 */
@Data
@TableName("t_template")
public class TemplateDO {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long ownerId;

    private String name;

    /** V13 新增：一句话简介，会员选模板时判断"适不适合我" */
    private String description;

    private String goal;

    private Integer daysPerWeek;

    private String status;

    private Integer version;

    private Long auditTaskId;

    private LocalDateTime publishedAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @TableLogic
    private Integer deleted;
}