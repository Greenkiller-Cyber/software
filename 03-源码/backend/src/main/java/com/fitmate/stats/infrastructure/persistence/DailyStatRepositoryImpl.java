package com.fitmate.stats.infrastructure.persistence;

import com.fitmate.stats.domain.DailyStatRepository;
import com.fitmate.stats.domain.TonnagePoint;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Repository
public class DailyStatRepositoryImpl implements DailyStatRepository {

    private final DailyStatMapper mapper;

    public DailyStatRepositoryImpl(DailyStatMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public void addSet(Long memberId, LocalDate statDate, BigDecimal weightKg, int reps) {
        BigDecimal tonnage = weightKg.multiply(BigDecimal.valueOf(reps));
        mapper.upsertAddSet(memberId, statDate, tonnage);
    }

    @Override
    public List<TonnagePoint> findRange(Long memberId, LocalDate from, LocalDate to) {
        return mapper.selectRange(memberId, from, to).stream()
                .map(d -> new TonnagePoint(d.getStatDate(), d.getTonnage(), d.getSets() == null ? 0 : d.getSets()))
                .toList();
    }
}