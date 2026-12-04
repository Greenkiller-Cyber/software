package com.fitmate.coach.infrastructure.persistence;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fitmate.coach.domain.Coach;
import com.fitmate.coach.domain.CoachOption;
import com.fitmate.coach.domain.CoachRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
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

    /**
     * 只列 ACTIVE 的教练：资质未通过的教练不该出现在会员的授权列表里 ——
     * 否则会员授权完才发现对方没资格，教练端也看不到数据。
     */
    @Override
    public List<CoachOption> listActive() {
        return mapper.selectList(Wrappers.<CoachDO>lambdaQuery()
                        .eq(CoachDO::getStatus, "ACTIVE")
                        .orderByAsc(CoachDO::getCoachId))
                .stream()
                .map(d -> new CoachOption(d.getCoachId(), d.getRealName(),
                        d.getYears() == null ? 0 : d.getYears(), d.getIntro()))
                .toList();
    }
}