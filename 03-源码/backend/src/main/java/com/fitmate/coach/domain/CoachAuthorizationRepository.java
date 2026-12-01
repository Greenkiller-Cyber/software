package com.fitmate.coach.domain;

import java.util.List;
import java.util.Optional;

/**
 * 授权仓储端口。
 *
 * <p>`findActivePair` 只按 (学员, 教练, ACTIVE) 查一条，**是否过期交给领域对象判断**：
 * 如果 SQL 里直接带 `expire_at > NOW()`，那么"过期但状态还是 ACTIVE"的行就查不出来，
 * 用户再次授权时会撞唯一索引报 500 —— 这是本项目特意避开的坑。
 */
public interface CoachAuthorizationRepository {

    Optional<CoachAuthorization> findActivePair(Long memberId, Long coachId);

    Optional<CoachAuthorization> findById(Long id);

    List<CoachAuthorization> listActiveByCoach(Long coachId);

    CoachAuthorization save(CoachAuthorization authorization);

    void revoke(Long id);
}