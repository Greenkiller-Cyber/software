package com.fitmate.execution.controller.dto;

import com.fitmate.execution.domain.WorkoutSession;

import java.time.LocalDateTime;

/**
 * 会话状态返回。
 */
public record SessionVO(Long id, Long planDayId, String status,
                        LocalDateTime startedAt, LocalDateTime finishedAt, Integer durationSec) {

    public static SessionVO of(WorkoutSession s) {
        return new SessionVO(s.id(), s.planDayId(), s.status() == null ? null : s.status().name(),
                s.startedAt(), s.finishedAt(), s.durationSec());
    }
}