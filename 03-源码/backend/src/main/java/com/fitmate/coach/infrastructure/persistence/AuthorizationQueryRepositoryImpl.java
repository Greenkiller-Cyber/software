package com.fitmate.coach.infrastructure.persistence;

import com.fitmate.coach.domain.AuthorizationQueryRepository;
import com.fitmate.coach.domain.AuthorizationScope;
import com.fitmate.coach.domain.AuthorizationStatus;
import com.fitmate.coach.domain.MemberAuthorizationView;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 会员授权列表实现。
 *
 * <p>`valid` 在这里算：状态 ACTIVE 且未过期。放在服务端算而不是前端，
 * 是为了让"能不能看数据"只有一处判定口径（与 AuthorizationService 的判断一致）。
 */
@Repository
public class AuthorizationQueryRepositoryImpl implements AuthorizationQueryRepository {

    private final AuthorizationQueryMapper mapper;

    public AuthorizationQueryRepositoryImpl(AuthorizationQueryMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public List<MemberAuthorizationView> listByMember(Long memberId) {
        LocalDateTime now = LocalDateTime.now();
        return mapper.listByMember(memberId).stream()
                .map(d -> new MemberAuthorizationView(
                        d.getId(), d.getCoachId(), d.getCoachName(),
                        AuthorizationScope.of(d.getScope()),
                        d.getExpireAt(), AuthorizationStatus.valueOf(d.getStatus()),
                        d.getRevokedAt(),
                        AuthorizationStatus.ACTIVE.name().equals(d.getStatus())
                                && d.getExpireAt() != null && d.getExpireAt().isAfter(now)))
                .toList();
    }
}