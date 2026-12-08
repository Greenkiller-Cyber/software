package com.fitmate.stats.application;

import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import com.fitmate.exercise.domain.MuscleGroup;
import com.fitmate.stats.application.dto.MuscleBalanceVO;
import com.fitmate.stats.domain.MuscleShare;
import com.fitmate.stats.domain.WeeklyReportQueryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 肌群平衡分析（FR-22）。
 *
 * <p>三个设计取舍：
 * <ol>
 *   <li><b>基准写明白</b>：拿"六肌群均分"当参照，且把这句话随数据返回（`baseline` 字段）。
 *       不写清楚基准，"你的胸部偏多"就变成了没有依据的断言。</li>
 *   <li><b>没练的肌群也要出现</b>：只返回练过的肌群，用户永远看不出"我从来没练腿"。</li>
 *   <li><b>用组数而不是容量做占比</b>：容量受重量影响（大肌群天然更重），组数才是"投入了多少"的近似；
 *       容量仍然返回，供"训练量是否够"的另一个视角。</li>
 * </ol>
 *
 * <p>默认看近 4 周：单周样本太少（错过一天就全变），4 周是常见训练周期，和计划周期一致。
 */
@Service
public class MuscleBalanceService {

    /** 默认窗口：4 周。 */
    private static final int DEFAULT_DAYS = 28;

    /** 一次最多看半年，防止前端误传导致明细全表扫描。 */
    private static final long MAX_RANGE_DAYS = 180;

    /** 均分基准：6 个肌群各占 100/6 ≈ 16.7%。 */
    private static final double EVEN_SHARE = 100.0 / MuscleGroup.values().length;

    /** 偏离均分超过 50% 视为偏少/偏多 —— 这是个粗粒度提示，不是训练学标准。 */
    private static final double TOLERANCE = 0.5;

    private final WeeklyReportQueryRepository queryRepository;

    public MuscleBalanceService(WeeklyReportQueryRepository queryRepository) {
        this.queryRepository = queryRepository;
    }

    @Transactional(readOnly = true)
    public MuscleBalanceVO balance(Long memberId, LocalDate from, LocalDate to) {
        LocalDate end = to == null ? LocalDate.now() : to;
        LocalDate start = from == null ? end.minusDays(DEFAULT_DAYS - 1L) : from;
        if (end.isBefore(start)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "结束日期不能早于开始日期");
        }
        if (ChronoUnit.DAYS.between(start, end) > MAX_RANGE_DAYS) {
            throw new BizException(ErrorCode.PARAM_INVALID, "查询范围不能超过 180 天");
        }

        List<MuscleShare> shares = queryRepository.muscleShares(memberId, start, end);
        Map<String, MuscleShare> byMuscle = new LinkedHashMap<>();
        shares.forEach(s -> byMuscle.put(s.muscle(), s));

        int totalSets = shares.stream().mapToInt(MuscleShare::sets).sum();
        BigDecimal totalTonnage = shares.stream()
                .map(MuscleShare::tonnage)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<MuscleBalanceVO.GroupBalance> groups = new ArrayList<>();
        for (MuscleGroup group : MuscleGroup.values()) {
            MuscleShare share = byMuscle.get(group.name());
            int sets = share == null ? 0 : share.sets();
            BigDecimal tonnage = share == null ? BigDecimal.ZERO : share.tonnage();
            double pct = totalSets == 0 ? 0 : round1(sets * 100.0 / totalSets);
            groups.add(new MuscleBalanceVO.GroupBalance(group.name(), group.getLabel(), sets, tonnage,
                    pct, levelOf(pct, totalSets), reasonOf(pct, totalSets, group.getLabel())));
        }
        groups.sort(Comparator.comparingInt(MuscleBalanceVO.GroupBalance::sets).reversed());

        return new MuscleBalanceVO(start.toString(), end.toString(), totalSets, totalTonnage,
                balanceIndexOf(groups), groups, adviceOf(groups, totalSets),
                "基准：六个肌群均分（每群约 " + round1(EVEN_SHARE) + "% 组数）。这是工程上的可用基准，"
                        + "不是训练学标准 —— 目标、动作选择与恢复能力都会改变合理区间。");
    }

    private String levelOf(double pct, int totalSets) {
        if (totalSets == 0) {
            return "NO_DATA";
        }
        if (pct < EVEN_SHARE * (1 - TOLERANCE)) {
            return "UNDER";
        }
        return pct > EVEN_SHARE * (1 + TOLERANCE) ? "OVER" : "BALANCED";
    }

    private String reasonOf(double pct, int totalSets, String label) {
        if (totalSets == 0) {
            return "这段时间没有记录";
        }
        String band = round1(EVEN_SHARE * (1 - TOLERANCE)) + "%–" + round1(EVEN_SHARE * (1 + TOLERANCE)) + "%";
        return switch (levelOf(pct, totalSets)) {
            case "UNDER" -> label + "只占 " + pct + "%，低于均分区间 " + band;
            case "OVER" -> label + "占 " + pct + "%，高于均分区间 " + band;
            default -> label + "占 " + pct + "%，落在均分区间 " + band;
        };
    }

    /** 最强/最弱（>0）的组数比：比"平衡度百分比"更好理解，也更能指出偏科程度。 */
    private Double balanceIndexOf(List<MuscleBalanceVO.GroupBalance> groups) {
        List<Integer> positive = groups.stream()
                .map(MuscleBalanceVO.GroupBalance::sets)
                .filter(s -> s > 0)
                .toList();
        if (positive.size() < 2) {
            return null;
        }
        int max = positive.stream().mapToInt(Integer::intValue).max().orElse(0);
        int min = positive.stream().mapToInt(Integer::intValue).min().orElse(0);
        return min == 0 ? null : round1((double) max / min);
    }

    private List<String> adviceOf(List<MuscleBalanceVO.GroupBalance> groups, int totalSets) {
        List<String> advice = new ArrayList<>();
        if (totalSets == 0) {
            advice.add("这段时间没有训练记录，先开始练，再谈平衡");
            return advice;
        }
        List<String> missing = groups.stream()
                .filter(g -> g.sets() == 0)
                .map(MuscleBalanceVO.GroupBalance::label)
                .toList();
        if (!missing.isEmpty()) {
            advice.add("完全没有练到：" + String.join("、", missing) + " —— 先给每个肌群安排最低维护量");
        }
        groups.stream()
                .filter(g -> "UNDER".equals(g.level()) && g.sets() > 0)
                .forEach(g -> advice.add(g.label() + "偏少（" + g.sets() + " 组），下周可加 2–3 组"));
        groups.stream()
                .filter(g -> "OVER".equals(g.level()))
                .findFirst()
                .ifPresent(g -> advice.add(g.label() + "占比偏高（" + g.share() + "%），注意别挤掉其他肌群的恢复"));
        if (advice.isEmpty()) {
            advice.add("六个肌群的投入比较均匀，保持当前分配即可");
        }
        return advice;
    }

    private static double round1(double value) {
        return BigDecimal.valueOf(value).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }
}