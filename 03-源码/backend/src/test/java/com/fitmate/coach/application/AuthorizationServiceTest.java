package com.fitmate.coach.application;

import com.fitmate.coach.domain.AuthorizationScope;
import com.fitmate.coach.domain.AuthorizationStatus;
import com.fitmate.coach.domain.Coach;
import com.fitmate.coach.domain.CoachAuthorization;
import com.fitmate.coach.domain.CoachAuthorizationRepository;
import com.fitmate.coach.domain.AuthorizationQueryRepository;
import com.fitmate.coach.domain.CoachOption;
import com.fitmate.coach.domain.CoachRepository;
import com.fitmate.coach.domain.MemberAuthorizationView;
import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 授权规则的单元测试 —— C1（多角色权限）的可验证证据。
 *
 * <p>重点覆盖三类边界：**谁能授权**、**过期/收回后还能不能看**、**重复授权会不会变成 500**。
 */
class AuthorizationServiceTest {

    private FakeAuthorizationRepository authorizationRepository;
    private FakeCoachRepository coachRepository;
    private AuthorizationService service;

    @BeforeEach
    void setUp() {
        authorizationRepository = new FakeAuthorizationRepository();
        coachRepository = new FakeCoachRepository();
        service = new AuthorizationService(authorizationRepository,
                new FakeAuthorizationQueryRepository(), coachRepository);
    }

    @Test
    @DisplayName("授权成功：默认 90 天、默认 SUMMARY（最小可见）")
    void grantUsesMinimalDefaults() {
        coachRepository.coach = Optional.of(new Coach(2L, "李强", "ACTIVE"));

        CoachAuthorization result = service.grant(1L, 2L, null, null);

        assertEquals(1L, result.memberId());
        assertEquals(2L, result.coachId());
        assertEquals(AuthorizationScope.SUMMARY, result.scope(), "未指定范围时应给最小可见");
        assertNotNull(result.expireAt());
        long days = java.time.Duration.between(LocalDateTime.now(), result.expireAt()).toDays();
        assertTrue(days >= 89 && days <= 90, "默认有效期应为 90 天，实际 " + days);
        assertEquals(1, authorizationRepository.saved.size());
    }

    @Test
    @DisplayName("不能给自己授权：403")
    void grantRejectsSelf() {
        BizException ex = assertThrows(BizException.class,
                () -> service.grant(2L, 2L, AuthorizationScope.DETAIL, 30));

        assertEquals(ErrorCode.FORBIDDEN, ex.getErrorCode());
        assertTrue(authorizationRepository.saved.isEmpty());
    }

    @Test
    @DisplayName("教练资质未通过审核：409")
    void grantRejectsInactiveCoach() {
        coachRepository.coach = Optional.of(new Coach(2L, "李强", "PENDING"));

        BizException ex = assertThrows(BizException.class,
                () -> service.grant(1L, 2L, AuthorizationScope.DETAIL, 30));

        assertEquals(ErrorCode.CONFLICT, ex.getErrorCode());
    }

    @Test
    @DisplayName("教练不存在：404")
    void grantRejectsMissingCoach() {
        coachRepository.coach = Optional.empty();

        BizException ex = assertThrows(BizException.class,
                () -> service.grant(1L, 99L, AuthorizationScope.DETAIL, 30));

        assertEquals(ErrorCode.NOT_FOUND, ex.getErrorCode());
    }

    @Test
    @DisplayName("重复授权（仍在有效期内）：409，而不是撞唯一索引变 500")
    void grantRejectsDuplicateActive() {
        coachRepository.coach = Optional.of(new Coach(2L, "李强", "ACTIVE"));
        authorizationRepository.active = Optional.of(active(1L, 2L, AuthorizationScope.DETAIL,
                LocalDateTime.now().plusDays(10)));

        BizException ex = assertThrows(BizException.class,
                () -> service.grant(1L, 2L, AuthorizationScope.DETAIL, 30));

        assertEquals(ErrorCode.CONFLICT, ex.getErrorCode());
        assertTrue(ex.getMessage().contains("请先收回"));
        assertTrue(authorizationRepository.revokedIds.isEmpty(), "有效授权不应被静默覆盖");
    }

    @Test
    @DisplayName("过期但仍为 ACTIVE 的行：先回收旧行再插入，避免唯一索引冲突")
    void grantRecyclesExpiredActiveRow() {
        coachRepository.coach = Optional.of(new Coach(2L, "李强", "ACTIVE"));
        CoachAuthorization expired = active(1L, 2L, AuthorizationScope.SUMMARY,
                LocalDateTime.now().minusDays(1));
        authorizationRepository.active = Optional.of(expired);

        CoachAuthorization result = service.grant(1L, 2L, AuthorizationScope.DETAIL, 30);

        assertEquals(List.of(expired.id()), authorizationRepository.revokedIds,
                "过期行应先被收回，否则 uk_active_pair 会拦下新插入");
        assertEquals(AuthorizationScope.DETAIL, result.scope());
    }

    @Test
    @DisplayName("有效期越界：400")
    void grantRejectsOutOfRangeDays() {
        coachRepository.coach = Optional.of(new Coach(2L, "李强", "ACTIVE"));

        BizException tooLong = assertThrows(BizException.class,
                () -> service.grant(1L, 2L, AuthorizationScope.DETAIL, 400));
        assertEquals(ErrorCode.PARAM_INVALID, tooLong.getErrorCode());

        BizException zero = assertThrows(BizException.class,
                () -> service.grant(1L, 2L, AuthorizationScope.DETAIL, 0));
        assertEquals(ErrorCode.PARAM_INVALID, zero.getErrorCode());
    }

    @Test
    @DisplayName("收回后再查看：403")
    void requireScopeRejectsAfterRevoke() {
        authorizationRepository.active = Optional.of(active(1L, 2L, AuthorizationScope.DETAIL,
                LocalDateTime.now().plusDays(10)));
        service.revoke(1L, 2L);

        BizException ex = assertThrows(BizException.class, () -> service.requireScope(2L, 1L));

        assertEquals(ErrorCode.FORBIDDEN, ex.getErrorCode());
    }

    @Test
    @DisplayName("未授权就查看：403（不是 404，避免探测学员是否存在）")
    void requireScopeRejectsWithoutAuthorization() {
        BizException ex = assertThrows(BizException.class, () -> service.requireScope(2L, 1L));

        assertEquals(ErrorCode.FORBIDDEN, ex.getErrorCode());
        assertTrue(ex.getMessage().contains("未获得"));
    }

    @Test
    @DisplayName("已过期（状态仍 ACTIVE）：403")
    void requireScopeRejectsExpired() {
        authorizationRepository.active = Optional.of(active(1L, 2L, AuthorizationScope.DETAIL,
                LocalDateTime.now().minusSeconds(1)));

        BizException ex = assertThrows(BizException.class, () -> service.requireScope(2L, 1L));

        assertEquals(ErrorCode.FORBIDDEN, ex.getErrorCode());
    }

    @Test
    @DisplayName("有效授权：返回授权范围（DETAIL）")
    void requireScopeReturnsScope() {
        authorizationRepository.active = Optional.of(active(1L, 2L, AuthorizationScope.DETAIL,
                LocalDateTime.now().plusDays(30)));

        assertEquals(AuthorizationScope.DETAIL, service.requireScope(2L, 1L));
    }

    @Test
    @DisplayName("收回不存在的授权：404")
    void revokeRejectsMissingAuthorization() {
        BizException ex = assertThrows(BizException.class, () -> service.revoke(1L, 2L));
        assertEquals(ErrorCode.NOT_FOUND, ex.getErrorCode());
    }

    // ---------------------------------------------------------------- 假对象

    private static CoachAuthorization active(Long memberId, Long coachId, AuthorizationScope scope,
                                             LocalDateTime expireAt) {
        return new CoachAuthorization(500L, memberId, coachId, scope, expireAt,
                AuthorizationStatus.ACTIVE, null);
    }

    private static class FakeAuthorizationRepository implements CoachAuthorizationRepository {
        Optional<CoachAuthorization> active = Optional.empty();
        final List<CoachAuthorization> saved = new ArrayList<>();
        final List<Long> revokedIds = new ArrayList<>();
        private long seq = 900L;

        @Override
        public Optional<CoachAuthorization> findActivePair(Long memberId, Long coachId) {
            // 收回后应查不到：假对象用标志位模拟
            return revokedIds.isEmpty() ? active : Optional.empty();
        }

        @Override
        public Optional<CoachAuthorization> findById(Long id) {
            return active.filter(a -> a.id().equals(id));
        }

        @Override
        public List<CoachAuthorization> listActiveByCoach(Long coachId) {
            return active.stream().filter(a -> a.coachId().equals(coachId)).toList();
        }

        @Override
        public CoachAuthorization save(CoachAuthorization authorization) {
            CoachAuthorization persisted = new CoachAuthorization(seq++, authorization.memberId(),
                    authorization.coachId(), authorization.scope(), authorization.expireAt(),
                    AuthorizationStatus.ACTIVE, null);
            saved.add(persisted);
            active = Optional.of(persisted);
            return persisted;
        }

        @Override
        public void revoke(Long id) {
            revokedIds.add(id);
        }
    }

    private static class FakeCoachRepository implements CoachRepository {
        @Override
        public List<CoachOption> listActive() {
            return List.of();
        }

        Optional<Coach> coach = Optional.empty();

        @Override
        public Optional<Coach> findById(Long coachId) {
            return coach.filter(c -> c.coachId().equals(coachId));
        }
    }

    /**
     * 会员授权列表的假实现：本测试只验证写路径，列表返回空即可。
     */
    private static class FakeAuthorizationQueryRepository implements AuthorizationQueryRepository {
        @Override
        public List<MemberAuthorizationView> listByMember(Long memberId) {
            return List.of();
        }
    }
}

