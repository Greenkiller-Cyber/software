package com.fitmate.stats.domain;

import java.math.BigDecimal;

/**
 * 判定徽章用的四个指标，一次查询算齐。
 *
 * <p>四个值来自三张表（`t_daily_stat`、`t_workout_session`、`t_set_record`+`t_exercise`），
 * 但**一次取回**再在内存里判定：6 条规则共用同一份指标，避免每条规则各查一遍库。
 * 连续打卡天数在 Java 里算（见 {@code BadgeServiceImpl#streakOf}），因为
 * "连续"是日期序列的性质，用 SQL 窗口函数写出来反而更难读、更难测。
 */
public record BadgeMetric(
        int sessions,
        BigDecimal tonnage,
        int streakDays,
        int muscleGroups
) {

    /** 空档案（新用户）：四项都是 0，前端据此显示 0%。 */
    public static BadgeMetric empty() {
        return new BadgeMetric(0, BigDecimal.ZERO, 0, 0);
    }
}