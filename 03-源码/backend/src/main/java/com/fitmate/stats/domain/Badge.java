package com.fitmate.stats.domain;

/**
 * 徽章定义（`t_badge` 的只读投影）。
 *
 * @param code          编码，与 {@link BadgeRule} 的枚举名对应，是"规则"的接线点
 * @param conditionDesc 获得条件的人话描述，直接展示给用户
 */
public record Badge(
        Long id,
        String code,
        String name,
        String conditionDesc,
        String iconUrl
) {
}