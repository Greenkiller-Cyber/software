package com.fitmate.coach.application.dto;

import com.fitmate.coach.domain.MemberAuthorizationView;

import java.time.LocalDateTime;

/**
 * 会员视角的授权项。
 *
 * @param id        授权 ID
 * @param coachId   教练 ID
 * @param coachName 教练姓名
 * @param scope     可见范围
 * @param expireAt  到期时间
 * @param status    ACTIVE / REVOKED / EXPIRED
 * @param valid     当前是否生效
 */
public record MyAuthorizationVO(Long id,
                                Long coachId,
                                String coachName,
                                String scope,
                                LocalDateTime expireAt,
                                String status,
                                boolean valid) {

    public static MyAuthorizationVO from(MemberAuthorizationView v) {
        return new MyAuthorizationVO(v.id(), v.coachId(), v.coachName(), v.scope().name(),
                v.expireAt(), v.status().name(), v.valid());
    }
}