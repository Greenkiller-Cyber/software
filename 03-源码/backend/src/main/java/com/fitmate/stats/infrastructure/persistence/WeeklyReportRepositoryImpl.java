package com.fitmate.stats.infrastructure.persistence;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fitmate.stats.domain.StoredWeeklyReport;
import com.fitmate.stats.domain.WeeklyReportRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 周报仓储实现。
 */
@Repository
public class WeeklyReportRepositoryImpl implements WeeklyReportRepository {

    private final WeeklyReportMapper mapper;

    public WeeklyReportRepositoryImpl(WeeklyReportMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Optional<StoredWeeklyReport> findByMemberAndWeek(Long memberId, LocalDate weekStart) {
        WeeklyReportDO d = mapper.selectOne(Wrappers.<WeeklyReportDO>lambdaQuery()
                .eq(WeeklyReportDO::getMemberId, memberId)
                .eq(WeeklyReportDO::getWeekStart, weekStart)
                .last("LIMIT 1"));
        return Optional.ofNullable(d)
                .map(row -> new StoredWeeklyReport(row.getWeekStart(), row.getPayloadJson(),
                        row.getGeneratedAt()));
    }

    @Override
    public void upsert(Long memberId, LocalDate weekStart, String payloadJson,
                       LocalDateTime generatedAt) {
        mapper.upsert(memberId, weekStart, payloadJson, generatedAt);
    }

    @Override
    public List<Long> activeMembers(LocalDate from, LocalDate to) {
        return mapper.activeMembers(from, to);
    }
}