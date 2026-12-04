package com.fitmate.stats.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 周报 Mapper。
 *
 * <p>写入用 `INSERT ... ON DUPLICATE KEY UPDATE`：`(member_id, week_start)` 唯一，
 * 定时任务重跑或用户手动刷新都会走这条语句，天然幂等。先查再插会在并发下有主键冲突。
 */
@Mapper
public interface WeeklyReportMapper extends BaseMapper<WeeklyReportDO> {

    @Insert("""
            INSERT INTO t_weekly_report (member_id, week_start, payload_json, generated_at)
            VALUES (#{memberId}, #{weekStart}, #{payloadJson}, #{generatedAt})
            ON DUPLICATE KEY UPDATE payload_json = VALUES(payload_json),
                                    generated_at = VALUES(generated_at)
            """)
    int upsert(@Param("memberId") Long memberId,
               @Param("weekStart") LocalDate weekStart,
               @Param("payloadJson") String payloadJson,
               @Param("generatedAt") LocalDateTime generatedAt);

    @Select("""
            SELECT DISTINCT member_id
              FROM t_daily_stat
             WHERE stat_date BETWEEN #{from} AND #{to}
               AND sets > 0
            """)
    List<Long> activeMembers(@Param("from") LocalDate from, @Param("to") LocalDate to);
}