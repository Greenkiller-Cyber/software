package com.fitmate.coach.infrastructure.persistence;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * "我的学员"连表查询结果。
 */
@Data
public class CoachMemberView {

    private Long memberId;

    private String nickname;

    private String scope;

    private LocalDateTime expireAt;

    private LocalDate lastTrainDate;

    private BigDecimal tonnage7d;
}