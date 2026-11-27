package com.fitmate.execution.domain;

import java.util.Optional;

/**
 * 训练会话仓储端口。
 */
public interface SessionRepository {

    WorkoutSession save(WorkoutSession session);

    Optional<WorkoutSession> findById(Long id);
}