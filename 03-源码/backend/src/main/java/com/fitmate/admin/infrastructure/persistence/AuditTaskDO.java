package com.fitmate.admin.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 审核工单持久化对象，对应 t_audit_task。
 */
@Data
@TableName("t_audit_task")
public class AuditTaskDO {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String targetType;

    private Long targetId;

    private String status;

    private Long reviewerId;

    private String comment;

    private LocalDateTime submittedAt;

    private LocalDateTime decidedAt;

    private Integer version;
}