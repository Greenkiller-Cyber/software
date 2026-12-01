package com.fitmate.plan.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 训练日持久化对象，对应 t_plan_day。
 */
@Data
@TableName("t_plan_day")
public class PlanDayDO {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long planId;

    private Integer weekIndex;

    private Integer dayIndex;

    private LocalDate planDate;

    private String focus;

    private String status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}