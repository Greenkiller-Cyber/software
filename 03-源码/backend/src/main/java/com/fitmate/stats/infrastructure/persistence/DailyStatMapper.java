package com.fitmate.stats.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * t_daily_stat 使用组合主键 (member_id, stat_date)，没有自增 id，
 * 因此<b>不继承</b> {@code BaseMapper}（继承会要求 @TableId，且 xxById 方法不可用）。
 * 本表只有两个操作：原子累加与区间查询，全部用显式 SQL 表达更清楚。
 */
@Mapper
public interface DailyStatMapper {

    /**
     * 累加一组。用 ON DUPLICATE KEY UPDATE 做原子 upsert：
     * 并发消费同一个用户同一天时，不需要先查再写（那会竞态丢数据）。
     */
    @Insert("""
            INSERT INTO t_daily_stat (member_id, stat_date, tonnage, sets, sessions, duration_sec)
            VALUES (#{memberId}, #{statDate}, #{tonnage}, 1, 0, 0)
            ON DUPLICATE KEY UPDATE
              tonnage = tonnage + #{tonnage},
              sets    = sets + 1
            """)
    int upsertAddSet(@Param("memberId") Long memberId,
                     @Param("statDate") LocalDate statDate,
                     @Param("tonnage") BigDecimal tonnage);

    @Select("""
            SELECT stat_date, tonnage, sets
              FROM t_daily_stat
             WHERE member_id = #{memberId}
               AND stat_date BETWEEN #{from} AND #{to}
             ORDER BY stat_date
            """)
    List<DailyStatDO> selectRange(@Param("memberId") Long memberId,
                                  @Param("from") LocalDate from,
                                  @Param("to") LocalDate to);
}