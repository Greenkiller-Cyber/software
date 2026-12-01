package com.fitmate.coach.infrastructure.persistence;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fitmate.coach.domain.AuthorizationScope;
import com.fitmate.coach.domain.AuthorizationStatus;
import com.fitmate.coach.domain.CoachAuthorization;
import com.fitmate.coach.domain.CoachAuthorizationRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 授权仓储实现。
 */
@Repository
public class CoachAuthorizationRepositoryImpl implements CoachAuthorizationRepository {

    private final CoachAuthorizationMapper mapper;

    public CoachAuthorizationRepositoryImpl(CoachAuthorizationMapper mapper) {
        this.mapper = mapper;
    }

    /**
     * 只按 (学员, 教练, ACTIVE) 查，**不带 expire_at 条件**：
     * 过期但仍为 ACTIVE 的行必须能被查出来，交给领域对象判断，
     * 否则再次授权会撞 uk_active_pair 唯一索引。
     */
    @Override
    public Optional<CoachAuthorization> findActivePair(Long memberId, Long coachId) {
        CoachAuthorizationDO d = mapper.selectOne(Wrappers.<CoachAuthorizationDO>lambdaQuery()
                .eq(CoachAuthorizationDO::getMemberId, memberId)
                .eq(CoachAuthorizationDO::getCoachId, coachId)
                .eq(CoachAuthorizationDO::getStatus, AuthorizationStatus.ACTIVE.name())
                .last("LIMIT 1"));
        return Optional.ofNullable(d).map(this::toDomain);
    }

    @Override
    public Optional<CoachAuthorization> findById(Long id) {
        return Optional.ofNullable(mapper.selectById(id)).map(this::toDomain);
    }

    @Override
    public List<CoachAuthorization> listActiveByCoach(Long coachId) {
        return mapper.selectList(Wrappers.<CoachAuthorizationDO>lambdaQuery()
                        .eq(CoachAuthorizationDO::getCoachId, coachId)
                        .eq(CoachAuthorizationDO::getStatus, AuthorizationStatus.ACTIVE.name())
                        .gt(CoachAuthorizationDO::getExpireAt, LocalDateTime.now()))
                .stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public CoachAuthorization save(CoachAuthorization authorization) {
        CoachAuthorizationDO d = new CoachAuthorizationDO();
        d.setMemberId(authorization.memberId());
        d.setCoachId(authorization.coachId());
        d.setScope(authorization.scope().name());
        d.setExpireAt(authorization.expireAt());
        d.setStatus(AuthorizationStatus.ACTIVE.name());
        mapper.insert(d);
        return new CoachAuthorization(d.getId(), d.getMemberId(), d.getCoachId(),
                AuthorizationScope.of(d.getScope()), d.getExpireAt(),
                AuthorizationStatus.valueOf(d.getStatus()), d.getRevokedAt());
    }

    @Override
    public void revoke(Long id) {
        CoachAuthorizationDO update = new CoachAuthorizationDO();
        update.setId(id);
        update.setStatus(AuthorizationStatus.REVOKED.name());
        update.setRevokedAt(LocalDateTime.now());
        mapper.updateById(update);
    }

    private CoachAuthorization toDomain(CoachAuthorizationDO d) {
        return new CoachAuthorization(d.getId(), d.getMemberId(), d.getCoachId(),
                AuthorizationScope.of(d.getScope()), d.getExpireAt(),
                AuthorizationStatus.valueOf(d.getStatus()), d.getRevokedAt());
    }
}