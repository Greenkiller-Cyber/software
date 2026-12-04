package com.fitmate.coach.domain;

import java.util.List;
import java.util.Optional;

/**
 * 教练仓储端口（只读）。
 */
public interface CoachRepository {

    Optional<Coach> findById(Long coachId);

    /** 已通过资质审核的教练，供会员授权时选择。 */
    List<CoachOption> listActive();
}