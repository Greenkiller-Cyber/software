package com.fitmate.stats.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 日聚合统计仓储端口。
 */
public interface DailyStatRepository {

    /**
     * 累加一组：tonnage += weightKg × reps，sets += 1。必须幂等的前提是调用方已去重。
     */
    void addSet(Long memberId, LocalDate statDate, BigDecimal weightKg, int reps);

    List<TonnagePoint> findRange(Long memberId, LocalDate from, LocalDate to);
}