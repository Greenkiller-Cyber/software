package com.fitmate.execution.infrastructure.persistence;

import com.fitmate.execution.domain.SessionRepository;
import com.fitmate.execution.domain.SessionStatus;
import com.fitmate.execution.domain.WorkoutSession;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class SessionRepositoryImpl implements SessionRepository {

    private final WorkoutSessionMapper mapper;

    public SessionRepositoryImpl(WorkoutSessionMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public WorkoutSession save(WorkoutSession session) {
        WorkoutSessionDO entity = toDO(session);
        if (entity.getId() == null) {
            mapper.insert(entity);
        } else {
            mapper.updateById(entity);
        }
        return toDomain(entity);
    }

    @Override
    public Optional<WorkoutSession> findById(Long id) {
        return Optional.ofNullable(mapper.selectById(id)).map(this::toDomain);
    }

    private WorkoutSessionDO toDO(WorkoutSession s) {
        WorkoutSessionDO d = new WorkoutSessionDO();
        d.setId(s.id());
        d.setPlanDayId(s.planDayId());
        d.setMemberId(s.memberId());
        d.setStartedAt(s.startedAt());
        d.setFinishedAt(s.finishedAt());
        d.setDurationSec(s.durationSec());
        d.setStatus(s.status() == null ? null : s.status().name());
        return d;
    }

    private WorkoutSession toDomain(WorkoutSessionDO d) {
        return new WorkoutSession(
                d.getId(),
                d.getPlanDayId(),
                d.getMemberId(),
                d.getStartedAt(),
                d.getFinishedAt(),
                d.getDurationSec(),
                d.getStatus() == null ? null : SessionStatus.valueOf(d.getStatus())
        );
    }
}