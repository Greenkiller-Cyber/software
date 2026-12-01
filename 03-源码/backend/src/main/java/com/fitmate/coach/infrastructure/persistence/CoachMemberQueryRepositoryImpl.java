package com.fitmate.coach.infrastructure.persistence;

import com.fitmate.coach.domain.CoachMemberQueryRepository;
import com.fitmate.coach.domain.CoachMemberRow;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

/**
 * "我的学员"查询实现。
 *
 * <p>这条 SQL 故意带上 `expire_at > NOW()`：列表展示只关心"现在还能看的"，
 * 过期的授权不该出现在教练的学员列表里（与"判定有效性"是两回事，那里由领域对象判）。
 */
@Repository
public class CoachMemberQueryRepositoryImpl implements CoachMemberQueryRepository {

    private final CoachMemberMapper mapper;

    public CoachMemberQueryRepositoryImpl(CoachMemberMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public List<CoachMemberRow> listMembers(Long coachId, LocalDate from) {
        return mapper.findMembers(coachId, from).stream()
                .map(v -> new CoachMemberRow(v.getMemberId(), v.getNickname(), v.getScope(),
                        v.getExpireAt(), v.getLastTrainDate(), v.getTonnage7d()))
                .toList();
    }
}