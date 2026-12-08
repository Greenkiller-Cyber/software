package com.fitmate.stats.application.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 肌群平衡分析（FR-22）。
 *
 * <p>**这里刻意不装作懂运动科学**：判定用的基准是"六个肌群均分"（每周每肌群约 16.7% 的组数），
 * 这是**工程上的可用基准**，不是权威训练学标准 —— 真正的建议区间取决于目标、动作选择与个人恢复能力。
 * 所以每个分组都带 `level` 与一句可读的理由，而不是甩一个"平衡度 0.62"的数字让用户猜。
 *
 * @param totalSets        区间内总组数
 * @param totalTonnage     区间内总容量
 * @param balanceIndex     最强/最弱肌群的组数比（最弱为 0 时为 null）；> 4 通常意味着明显偏科
 * @param groups           六个肌群全覆盖（没练的也在，`sets = 0`），按组数降序
 * @param advice           由规则生成的提示，前端直接展示，不做二次判断
 * @param baseline         "均分基准"的说明文字，跟着数据一起返回，避免被当成行业标准
 */
public record MuscleBalanceVO(
        String from,
        String to,
        int totalSets,
        BigDecimal totalTonnage,
        Double balanceIndex,
        List<GroupBalance> groups,
        List<String> advice,
        String baseline
) {

    /**
     * @param muscle  肌群枚举名
     * @param label   中文名
     * @param share   组数占比百分比（0–100，一位小数）
     * @param level   UNDER / BALANCED / OVER，相对均分基准的 ±50% 划分
     * @param reason  为什么给这个 level，用于界面直接展示
     */
    public record GroupBalance(
            String muscle,
            String label,
            int sets,
            BigDecimal tonnage,
            double share,
            String level,
            String reason
    ) {
    }
}