package com.fitmate.plan.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 计划持久化对象，对应 t_plan。
 *
 * <p>注意 `active_member_id` 是数据库生成列（由 status 推导），这里<b>不映射</b>：
 * 映射了会出现在 INSERT 语句里，MySQL 会报 "The value specified for generated column ... is not allowed"。
 */
@Data
@TableName("t_plan")
public class PlanDO {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long memberId;

    private Long sourceTemplateId;

    private String snapshotJson;

    private String goal;

    private LocalDate startDate;

    private Integer totalWeeks;

    private Integer currentWeek;

    private String status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @TableLogic
    private Integer deleted;
}