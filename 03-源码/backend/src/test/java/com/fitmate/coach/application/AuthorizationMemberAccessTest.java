package com.fitmate.coach.application;

import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 适配器只做一件事：把"能不能写点评"的判定**委托**给授权服务。
 *
 * <p>这两条用例守的不是代码，而是"判定只有一处"：如果哪天有人在这里另写一套判断
 * （比如只看 status 不看 expire_at），测试不会红，但线上会出现"授权过期还能点评"。
 * 所以断言的是**委托行为本身** —— 未授权时原样抛 403，不吞不换码。
 */
class AuthorizationMemberAccessTest {

    @Test
    @DisplayName("授权有效：不抛异常")
    void allowsWhenAuthorized() {
        AuthorizationMemberAccess access = new AuthorizationMemberAccess(new StubAuthService(true));

        assertDoesNotThrow(() -> access.requireAuthorized(2L, 1L));
    }

    @Test
    @DisplayName("授权无效：原样抛 403，不吞不换码")
    void rejectsWhenUnauthorized() {
        AuthorizationMemberAccess access = new AuthorizationMemberAccess(new StubAuthService(false));

        BizException e = assertThrows(BizException.class, () -> access.requireAuthorized(2L, 1L));

        assertEquals(ErrorCode.FORBIDDEN, e.getErrorCode());
    }

    /** 只覆写 requireScope 的桩：AuthorizationService 的其他分支不在本用例射程内。 */
    private static class StubAuthService extends AuthorizationService {

        private final boolean authorized;

        StubAuthService(boolean authorized) {
            super(null, null, null);
            this.authorized = authorized;
        }

        @Override
        public com.fitmate.coach.domain.AuthorizationScope requireScope(Long coachId, Long memberId) {
            if (!authorized) {
                throw new BizException(ErrorCode.FORBIDDEN, "未获得该会员的数据查看授权");
            }
            return com.fitmate.coach.domain.AuthorizationScope.SUMMARY;
        }
    }
}