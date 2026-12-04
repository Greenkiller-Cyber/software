package com.fitmate.coach.domain;

import java.time.LocalDateTime;

/**
 * 会员视角的一条授权记录（含教练姓名，避免前端再查一次）。
 *
 * @param id        授权 ID
 * @param coachId   教练 ID
 * @param coachName 教练姓名
 * @param scope     可见范围
 * @param expireAt  到期时间
 * @param status    ACTIVE / REVOKED / EXPIRED
 * @param revokedAt 收回时间
 * @param valid     当前是否有效（服务端按"状态 ACTIVE 且未过期"算好，前端直接用）
 */
public record MemberAuthorizationView(Long id,
                                      Long coachId,
                                      String coachName,
                                      AuthorizationScope scope,
                                      LocalDateTime expireAt,
                                      AuthorizationStatus status,
                                      LocalDateTime revokedAt,
                                      boolean valid) {
}