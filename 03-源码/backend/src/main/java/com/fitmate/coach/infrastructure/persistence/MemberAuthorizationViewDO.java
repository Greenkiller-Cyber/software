package com.fitmate.coach.infrastructure.persistence;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 会员授权列表的查询结果（t_coach_authorization + t_coach 关联）。
 */
@Data
public class MemberAuthorizationViewDO {

    private Long id;

    private Long coachId;

    private String coachName;

    private String scope;

    private LocalDateTime expireAt;

    private String status;

    private LocalDateTime revokedAt;
}