package com.fitmate.execution.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 组次记录持久化对象，对应 t_set_record。
 */
@Data
@TableName("t_set_record")
public class SetRecordDO {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long sessionId;

    private Long exerciseId;

    private Integer setIndex;

    private BigDecimal weightKg;

    private Integer reps;

    private Integer rpe;

    private String clientToken;

    private LocalDateTime createdAt;
}