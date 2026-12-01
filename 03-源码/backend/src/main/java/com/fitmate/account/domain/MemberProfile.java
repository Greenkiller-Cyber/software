package com.fitmate.account.domain;

import java.math.BigDecimal;

/**
 * 健身者档案（领域对象）。
 *
 * @param goal              训练目标，决定计划模板的选取
 * @param equipmentMask     器械位掩码：1 杠铃 / 2 哑铃 / 4 器械 / 8 弹力带 / 16 徒手
 * @param coachVisibleScope 默认可见范围：NONE / SUMMARY / DETAIL
 */
public record MemberProfile(
        Long memberId,
        BigDecimal heightCm,
        BigDecimal weightKg,
        BigDecimal trainingYears,
        String goal,
        Integer equipmentMask,
        String coachVisibleScope
) {
}