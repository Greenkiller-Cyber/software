package com.fitmate.coach.application;

import com.fitmate.coach.domain.MemberAccessPort;
import org.springframework.stereotype.Service;

/**
 * {@link MemberAccessPort} 的实现：转调授权服务。
 *
 * <p>放在 application 而不是 infrastructure，是因为它依赖的是 application 层的
 * {@code AuthorizationService}；放到 infrastructure 就变成反向依赖（R-04）。
 */
@Service
public class AuthorizationMemberAccess implements MemberAccessPort {

    private final AuthorizationService authorizationService;

    public AuthorizationMemberAccess(AuthorizationService authorizationService) {
        this.authorizationService = authorizationService;
    }

    @Override
    public void requireAuthorized(Long coachId, Long memberId) {
        // 复用同一处判定：授权是否生效只在这里定义一次（now < expireAt，且不看缓存）
        authorizationService.requireScope(coachId, memberId);
    }
}