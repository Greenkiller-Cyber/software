package com.fitmate.stats.infrastructure.persistence;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 徽章相关查询的行对象（MyBatis 结果映射用）。
 *
 * <p>四个指标来自不同的聚合，放在同一个行对象里只是因为它们总是一起用。
 */
public class BadgeMetricRow {

    private Integer sessions;
    private BigDecimal tonnage;
    private Integer muscleGroups;

    public Integer getSessions() {
        return sessions;
    }

    public void setSessions(Integer sessions) {
        this.sessions = sessions;
    }

    public BigDecimal getTonnage() {
        return tonnage;
    }

    public void setTonnage(BigDecimal tonnage) {
        this.tonnage = tonnage;
    }

    public Integer getMuscleGroups() {
        return muscleGroups;
    }

    public void setMuscleGroups(Integer muscleGroups) {
        this.muscleGroups = muscleGroups;
    }

    /** 单独一行用来取日期（连续打卡计算用）。 */
    public static class DateRow {
        private LocalDate statDate;

        public LocalDate getStatDate() {
            return statDate;
        }

        public void setStatDate(LocalDate statDate) {
            this.statDate = statDate;
        }
    }
}