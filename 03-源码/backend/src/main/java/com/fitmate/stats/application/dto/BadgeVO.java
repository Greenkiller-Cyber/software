package com.fitmate.stats.application.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 徽章视图（含进度）。
 *
 * <p>`current` 与 `target` 用 BigDecimal/int 分开给，前端直接算百分比；
 * 不在后端算百分比是因为"50% 该显示 50 还是 50.0"是展示问题，交给展示层。
 *
 * @param ruleAvailable false = 库里有这个徽章，但代码没有对应规则（先上线文案的情况）
 */
public record BadgeVO(
        String code,
        String name,
        String conditionDesc,
        String iconUrl,
        boolean earned,
        LocalDateTime earnedAt,
        BigDecimal current,
        int target,
        String unit,
        boolean ruleAvailable
) {
}