package com.fitmate.coach.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 教练持久化对象，对应 t_coach（主键是 coach_id，不是 id）。
 */
@Data
@TableName("t_coach")
public class CoachDO {

    @TableId
    private Long coachId;

    private String realName;

    private String certifications;

    private Integer years;

    private String intro;

    private String status;

    private Long auditTaskId;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @TableLogic
    private Integer deleted;
}