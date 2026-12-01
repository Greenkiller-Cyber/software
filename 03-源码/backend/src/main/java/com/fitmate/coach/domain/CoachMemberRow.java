package com.fitmate.coach.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * "我的学员"读模型。
 *
 * <p>为什么单独定义：它由三张表聚合（授权 + 用户 + 日统计），既不是授权聚合的一部分，
 * 也不是用户聚合的一部分。把它做成读模型而不是往 CoachAuthorization 上挂字段，
 * 可以避免领域对象为了展示需求不断变胖。
 */
public record CoachMemberRow(
        Long memberId,
        String nickname,
        String scope,
        LocalDateTime expireAt,
        LocalDate lastTrainDate,
        BigDecimal tonnage7d
) {
}