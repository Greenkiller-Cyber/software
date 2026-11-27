package com.fitmate.stats.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 日聚合统计持久化对象，对应 t_daily_stat（组合主键 member_id + stat_date）。
 */
@Data
@TableName("t_daily_stat")
public class DailyStatDO {

    private Long memberId;

    private LocalDate statDate;

    private BigDecimal tonnage;

    private Integer sets;

    private Integer sessions;

    private Integer durationSec;
}