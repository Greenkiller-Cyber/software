package com.fitmate.execution.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 训练会话持久化对象，对应 t_workout_session。
 */
@Data
@TableName("t_workout_session")
public class WorkoutSessionDO {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long planDayId;

    private Long memberId;

    private LocalDateTime startedAt;

    private LocalDateTime finishedAt;

    private Integer durationSec;

    private String status;
}