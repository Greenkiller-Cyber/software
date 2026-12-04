package com.fitmate.stats.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 周报仓储端口。
 *
 * <p>`upsert` 而不是 insert：`(member_id, week_start)` 上有唯一索引，
 * 重复生成（定时任务重跑、用户手动刷新）应当覆盖而不是报主键冲突。
 */
public interface WeeklyReportRepository {

    Optional<StoredWeeklyReport> findByMemberAndWeek(Long memberId, LocalDate weekStart);

    /** 写入或覆盖快照。 */
    void upsert(Long memberId, LocalDate weekStart, String payloadJson, LocalDateTime generatedAt);

    /** 指定区间内有训练记录的用户（定时任务只为这些人生成，避免全表扫用户）。 */
    List<Long> activeMembers(LocalDate from, LocalDate to);
}