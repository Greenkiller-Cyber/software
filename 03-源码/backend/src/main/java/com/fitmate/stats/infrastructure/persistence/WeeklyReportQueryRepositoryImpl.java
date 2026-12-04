package com.fitmate.stats.infrastructure.persistence;

import com.fitmate.stats.domain.MuscleShare;
import com.fitmate.stats.domain.WeeklyReportQueryRepository;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 周报补充数据源实现：按肌群汇总 + 计划完成情况。
 */
@Repository
public class WeeklyReportQueryRepositoryImpl implements WeeklyReportQueryRepository {

    private final WeeklyReportQueryMapper mapper;

    public WeeklyReportQueryRepositoryImpl(WeeklyReportQueryMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public List<MuscleShare> muscleShares(Long memberId, LocalDate from, LocalDate to) {
        return mapper.muscleShares(memberId, from, to).stream()
                .map(v -> new MuscleShare(v.getMuscle(),
                        v.getTonnage() == null ? BigDecimal.ZERO : v.getTonnage(),
                        v.getSets() == null ? 0 : v.getSets()))
                .toList();
    }

    @Override
    public PlanProgress planProgress(Long memberId, LocalDate from, LocalDate to) {
        ProgressView v = mapper.planProgress(memberId, from, to);
        if (v == null) {
            return PlanProgress.empty();
        }
        return new PlanProgress(v.getPlanned() == null ? 0 : v.getPlanned(),
                v.getDone() == null ? 0 : v.getDone());
    }
}