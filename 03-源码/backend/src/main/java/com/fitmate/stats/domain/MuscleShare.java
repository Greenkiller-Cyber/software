package com.fitmate.stats.domain;

import java.math.BigDecimal;

/**
 * 某个肌群在本周的训练占比。
 *
 * @param muscle  肌群枚举名：CHEST / BACK / LEGS / SHOULDER / ARMS / CORE
 * @param tonnage 该肌群容量
 * @param sets    该肌群组数
 */
public record MuscleShare(String muscle, BigDecimal tonnage, int sets) {
}