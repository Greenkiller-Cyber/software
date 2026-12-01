package com.fitmate.coach.infrastructure.persistence;

import com.fitmate.coach.domain.Coach;
import com.fitmate.coach.domain.CoachRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * 教练仓储实现（只读）。
 */
@Repository
public class CoachRepositoryImpl implements CoachRepository {

    private final CoachMapper mapper;

    public CoachRepositoryImpl(CoachMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Optional<Coach> findById(Long coachId) {
        return Optional.ofNullable(mapper.selectById(coachId))
                .map(d -> new Coach(d.getCoachId(), d.getRealName(), d.getStatus()));
    }
}