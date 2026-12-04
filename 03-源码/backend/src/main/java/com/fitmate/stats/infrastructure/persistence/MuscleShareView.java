package com.fitmate.stats.infrastructure.persistence;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 肌群汇总查询结果。
 */
@Data
public class MuscleShareView {

    private String muscle;

    private BigDecimal tonnage;

    private Integer sets;
}