package com.fitmate.coach.domain;

import java.util.Optional;

/**
 * 教练仓储端口（只读）。
 */
public interface CoachRepository {

    Optional<Coach> findById(Long coachId);
}