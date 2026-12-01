package com.fitmate.coach.domain;

import java.time.LocalDateTime;

/**
 * 学员对教练的一条授权。
 *
 * @param scope    可见范围（SUMMARY / DETAIL）
 * @param expireAt 到期时间；判定有效性时以"当前时间 < expireAt"为准
 */
public record CoachAuthorization(
        Long id,
        Long memberId,
        Long coachId,
        AuthorizationScope scope,
        LocalDateTime expireAt,
        AuthorizationStatus status,
        LocalDateTime revokedAt
) {

    /** 是否仍然有效：状态为 ACTIVE 且未过期。 */
    public boolean isValidAt(LocalDateTime now) {
        return status == AuthorizationStatus.ACTIVE && expireAt != null && expireAt.isAfter(now);
    }
}