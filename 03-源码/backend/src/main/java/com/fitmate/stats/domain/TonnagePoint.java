package com.fitmate.stats.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 某一天的训练容量。容量 = Σ(重量 × 次数)。
 */
public record TonnagePoint(LocalDate statDate, BigDecimal tonnage, int sets) {
}