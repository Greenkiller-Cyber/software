package com.fitmate.coach.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 授权持久化对象，对应 t_coach_authorization。
 *
 * <p>两个生成列（active_member_id / active_coach_id）不映射：它们由 status 推导，
 * 映射进 DO 会让 INSERT 直接报 "value specified for generated column is not allowed"。
 */
@Data
@TableName("t_coach_authorization")
public class CoachAuthorizationDO {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long memberId;

    private Long coachId;

    private String scope;

    private LocalDateTime expireAt;

    private String status;

    private LocalDateTime revokedAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}