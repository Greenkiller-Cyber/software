package com.fitmate.stats.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 周报持久化对象，对应 t_weekly_report。
 */
@Data
@TableName("t_weekly_report")
public class WeeklyReportDO {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long memberId;

    private LocalDate weekStart;

    private String payloadJson;

    private LocalDateTime generatedAt;
}