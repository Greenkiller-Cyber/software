package com.fitmate.stats.application;

import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import com.fitmate.stats.domain.DailyStatRepository;
import com.fitmate.stats.domain.TonnagePoint;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * 统计查询。只读聚合表，不扫明细（§4.5 的"查询走聚合"）。
 */
@Service
public class StatsQueryService {

    /** 一次最多查一年，防止前端误传导致全表扫描。 */
    private static final long MAX_RANGE_DAYS = 365;

    private final DailyStatRepository dailyStatRepository;

    public StatsQueryService(DailyStatRepository dailyStatRepository) {
        this.dailyStatRepository = dailyStatRepository;
    }

    public TonnageSeries tonnage(Long memberId, LocalDate from, LocalDate to) {
        if (from == null || to == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "起止日期不能为空");
        }
        if (to.isBefore(from)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "结束日期不能早于开始日期");
        }
        if (ChronoUnit.DAYS.between(from, to) > MAX_RANGE_DAYS) {
            throw new BizException(ErrorCode.PARAM_INVALID, "查询范围不能超过 365 天");
        }

        List<TonnagePoint> points = dailyStatRepository.findRange(memberId, from, to);
        BigDecimal total = points.stream()
                .map(TonnagePoint::tonnage)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        int totalSets = points.stream().mapToInt(TonnagePoint::sets).sum();

        return new TonnageSeries(from, to, total, totalSets, points);
    }

    /**
     * 容量序列。total 为区间总容量，便于前端直接展示而无需二次求和。
     */
    public record TonnageSeries(LocalDate from, LocalDate to, BigDecimal total, int totalSets,
                                List<TonnagePoint> points) {
    }
}