package com.fitmate.stats.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import com.fitmate.stats.domain.DailyStatRepository;
import com.fitmate.stats.domain.MuscleShare;
import com.fitmate.stats.domain.TonnagePoint;
import com.fitmate.stats.domain.WeeklyReport;
import com.fitmate.stats.domain.WeeklyReportPayload;
import com.fitmate.stats.domain.WeeklyReportQueryRepository;
import com.fitmate.stats.domain.WeeklyReportRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 周报生成（FR-24 / UC-08）。
 *
 * <p>三条规则决定了这个类的结构：
 * <ol>
 *   <li><b>进行中的周不落快照</b>：本周还没结束，数据还会变，落库只会得到一份过时的快照。
 *       所以 `weekStart + 7 <= 今天` 才持久化，否则实时算一份返回（`finalWeek=false`）。</li>
 *   <li><b>已结束的周只算一次</b>：有快照就直接读，保证"历史结论不会被后续补录改写"。</li>
 *   <li><b>建议由规则生成</b>：容量环比、缺练部位、连续性，都是可复算的判断，
 *       不是随机文案 —— 否则答辩问"为什么给这条建议"就答不上来。</li>
 * </ol>
 */
@Service
public class WeeklyReportService {

    private final DailyStatRepository dailyStatRepository;
    private final WeeklyReportRepository weeklyReportRepository;
    private final WeeklyReportQueryRepository queryRepository;
    private final ObjectMapper objectMapper;

    public WeeklyReportService(DailyStatRepository dailyStatRepository,
                               WeeklyReportRepository weeklyReportRepository,
                               WeeklyReportQueryRepository queryRepository,
                               ObjectMapper objectMapper) {
        this.dailyStatRepository = dailyStatRepository;
        this.weeklyReportRepository = weeklyReportRepository;
        this.queryRepository = queryRepository;
        this.objectMapper = objectMapper;
    }

    /**
     * 取某周周报：已结束的周优先读快照，没有则生成并落库；本周则实时计算。
     *
     * @param weekStart 周一日期，非周一自动纠正为该周周一
     */
    public WeeklyReport getOrGenerate(Long memberId, LocalDate weekStart) {
        LocalDate monday = normalizeToMonday(weekStart);
        if (monday.isAfter(LocalDate.now())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "不能查看未来周次的周报");
        }

        boolean finished = monday.plusDays(7).isBefore(LocalDate.now().plusDays(1));
        if (finished) {
            Optional<WeeklyReport> cached = weeklyReportRepository.findByMemberAndWeek(memberId, monday)
                    .map(stored -> new WeeklyReport(null, memberId, monday,
                            parsePayload(memberId, monday, stored.payloadJson()),
                            stored.generatedAt(), true));
            if (cached.isPresent()) {
                return cached.get();
            }
        }

        WeeklyReportPayload payload = compute(memberId, monday);
        String json = writeJson(payload);
        LocalDateTime now = LocalDateTime.now();
        if (finished) {
            weeklyReportRepository.upsert(memberId, monday, json, now);
        }
        return new WeeklyReport(null, memberId, monday, payload, now, finished);
    }

    /**
     * 定时任务入口：为上周有训练记录的用户生成快照。
     *
     * <p>幂等：同一周重复执行走 upsert，不会产生重复行，也不会重复计数。
     *
     * @return 生成成功的用户数
     */
    public int generateForAll(LocalDate weekStart) {
        LocalDate monday = normalizeToMonday(weekStart);
        LocalDate sunday = monday.plusDays(6);
        List<Long> members = weeklyReportRepository.activeMembers(monday, sunday);
        LocalDateTime now = LocalDateTime.now();
        int count = 0;
        for (Long memberId : members) {
            weeklyReportRepository.upsert(memberId, monday, writeJson(compute(memberId, monday)), now);
            count++;
        }
        return count;
    }

    private WeeklyReportPayload compute(Long memberId, LocalDate monday) {
        LocalDate sunday = monday.plusDays(6);
        List<TonnagePoint> points = dailyStatRepository.findRange(memberId, monday, sunday);
        BigDecimal total = points.stream().map(TonnagePoint::tonnage)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        int totalSets = points.stream().mapToInt(TonnagePoint::sets).sum();
        int trainingDays = (int) points.stream().filter(p -> p.sets() > 0).count();

        LocalDate bestDate = null;
        BigDecimal bestTonnage = BigDecimal.ZERO;
        for (TonnagePoint p : points) {
            if (p.tonnage().compareTo(bestTonnage) > 0) {
                bestTonnage = p.tonnage();
                bestDate = p.statDate();
            }
        }

        List<MuscleShare> muscles = queryRepository.muscleShares(memberId, monday, sunday);
        WeeklyReportQueryRepository.PlanProgress progress =
                queryRepository.planProgress(memberId, monday, sunday);
        Double completionRate = progress.planned() == 0 ? null
                : round(progress.done() * 100.0 / progress.planned());

        BigDecimal prev = dailyStatRepository
                .findRange(memberId, monday.minusWeeks(1), monday.minusDays(1))
                .stream().map(TonnagePoint::tonnage).reduce(BigDecimal.ZERO, BigDecimal::add);

        List<String> advice = buildAdvice(trainingDays, total, prev, muscles, progress);

        return new WeeklyReportPayload(monday, total, totalSets, trainingDays, bestDate, bestTonnage,
                progress.planned(), progress.done(), completionRate, prev, muscles, advice);
    }

    /**
     * 建议规则。顺序即优先级：先说"没练"，再说"练少了"，最后才谈强度变化。
     */
    private List<String> buildAdvice(int trainingDays, BigDecimal total, BigDecimal prev,
                                     List<MuscleShare> muscles, WeeklyReportQueryRepository.PlanProgress progress) {
        List<String> advice = new ArrayList<>();
        if (trainingDays == 0) {
            advice.add("本周没有训练记录。先定一个能完成的小目标：每周 2 次、每次 3 个动作。");
            return advice;
        }
        if (trainingDays < 3) {
            advice.add("本周训练 " + trainingDays + " 天，低于建议的 3 天。可以把训练日固定在周历里，减少临时决策。");
        }
        if (prev.signum() > 0) {
            BigDecimal delta = total.subtract(prev)
                    .multiply(BigDecimal.valueOf(100))
                    .divide(prev, 0, RoundingMode.HALF_UP);
            if (delta.compareTo(BigDecimal.valueOf(-10)) < 0) {
                advice.add("容量比上周下降 " + delta.abs() + "%，优先检查睡眠与恢复，而不是直接加量。");
            } else if (delta.compareTo(BigDecimal.valueOf(20)) > 0) {
                advice.add("容量比上周提升 " + delta + "%，涨幅偏快，注意关节与腰背的反应。");
            }
        }
        boolean hasLegs = muscles.stream().anyMatch(m -> "LEGS".equals(m.muscle()));
        boolean hasBack = muscles.stream().anyMatch(m -> "BACK".equals(m.muscle()));
        if (!hasLegs) {
            advice.add("本周没有下肢训练，补一次深蹲或罗马尼亚硬拉。");
        }
        if (!hasBack) {
            advice.add("本周没有背部训练，补一次划船或引体向上，避免前后失衡。");
        }
        if (progress.planned() > 0 && progress.done() < progress.planned()) {
            advice.add("计划内 " + progress.planned() + " 个训练日完成 " + progress.done()
                    + " 个，未完成的部分可以在下周初补，别堆积。");
        }
        if (advice.isEmpty()) {
            advice.add("节奏稳定：训练天数与容量都在合理区间，保持当前安排。");
        }
        return advice;
    }

    /**
     * 解析快照。损坏时退化为重新计算，而不是让接口 500 ——
     * 一份周报读不出来，不该阻断用户看统计。
     */
    private WeeklyReportPayload parsePayload(Long memberId, LocalDate weekStart, String json) {
        try {
            return objectMapper.readValue(json, WeeklyReportPayload.class);
        } catch (JsonProcessingException e) {
            return compute(memberId, weekStart);
        }
    }

    private String writeJson(WeeklyReportPayload payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new BizException(ErrorCode.INTERNAL, "周报序列化失败");
        }
    }

    private LocalDate normalizeToMonday(LocalDate date) {
        if (date == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "周起始日不能为空");
        }
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    private Double round(double value) {
        return BigDecimal.valueOf(value).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }
}