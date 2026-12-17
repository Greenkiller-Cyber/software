package com.fitmate.stats.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.fitmate.common.BizException;
import com.fitmate.stats.domain.DailyStatRepository;
import com.fitmate.stats.domain.MuscleShare;
import com.fitmate.stats.domain.StoredWeeklyReport;
import com.fitmate.stats.domain.TonnagePoint;
import com.fitmate.stats.domain.WeeklyReport;
import com.fitmate.stats.domain.WeeklyReportQueryRepository;
import com.fitmate.stats.domain.WeeklyReportRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 周报生成规则测试。
 *
 * <p>重点不是"能不能算总和"，而是三条口径：
 * **进行中的周不落快照**、**已结束的周只算一次**、**建议由规则推出而不是随机文案**。
 */
class WeeklyReportServiceTest {

    private FakeDailyStatRepository dailyStatRepository;
    private FakeWeeklyReportRepository reportRepository;
    private FakeQueryRepository queryRepository;
    private WeeklyReportService service;

    /**
     * 「未来周」必须相对真实今天判断 —— 服务层用的是 LocalDate.now()。
     * 这里原来写死 2026-12-03，跑到 12 月中旬之后 today+2 周就变成了「本周」，测试会自己过期。
     */
    private final LocalDate today = LocalDate.now();

    @BeforeEach
    void setUp() {
        dailyStatRepository = new FakeDailyStatRepository();
        reportRepository = new FakeWeeklyReportRepository();
        queryRepository = new FakeQueryRepository();
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        service = new WeeklyReportService(dailyStatRepository, reportRepository, queryRepository,
                mapper);
    }

    @Test
    @DisplayName("空周：训练天数 0，建议先从小目标开始")
    void emptyWeekGivesStarterAdvice() {
        WeeklyReport report = service.getOrGenerate(1L, LocalDate.of(2026, 11, 23));

        assertEquals(0, report.payload().trainingDays());
        assertEquals(0, BigDecimal.ZERO.compareTo(report.payload().totalTonnage()));
        assertEquals(1, report.payload().advice().size());
        assertTrue(report.payload().advice().get(0).contains("没有训练记录"));
    }

    @Test
    @DisplayName("非周一的日期归一到本周周一")
    void normalizesToMonday() {
        WeeklyReport report = service.getOrGenerate(1L, LocalDate.of(2026, 11, 26));

        assertEquals(LocalDate.of(2026, 11, 23), report.weekStart());
    }

    @Test
    @DisplayName("未来周次：400")
    void futureWeekRejected() {
        BizException ex = assertThrows(BizException.class,
                () -> service.getOrGenerate(1L, today.plusWeeks(2)));

        assertEquals(com.fitmate.common.ErrorCode.PARAM_INVALID, ex.getErrorCode());
    }

    @Test
    @DisplayName("已结束的周：落快照，第二次读快照而不是重算")
    void finishedWeekIsPersistedAndCached() {
        dailyStatRepository.points.put(LocalDate.of(2026, 11, 24),
                new TonnagePoint(LocalDate.of(2026, 11, 24), new BigDecimal("1000"), 10));

        WeeklyReport first = service.getOrGenerate(1L, LocalDate.of(2026, 11, 23));

        assertTrue(first.finalWeek());
        assertEquals(1, reportRepository.stored.size(), "已结束的周应落库");

        // 之后数据变了（比如补录），再读仍应是快照里的旧值
        dailyStatRepository.points.put(LocalDate.of(2026, 11, 25),
                new TonnagePoint(LocalDate.of(2026, 11, 25), new BigDecimal("9999"), 30));
        WeeklyReport second = service.getOrGenerate(1L, LocalDate.of(2026, 11, 23));

        assertEquals(0, new BigDecimal("1000").compareTo(second.payload().totalTonnage()),
                "快照语义：历史结论不被后续补录改写");
        assertEquals(1, second.payload().trainingDays());
    }

    @Test
    @DisplayName("进行中的周：不落快照，finalWeek=false")
    void currentWeekIsLive() {
        // 必须用真实的今天：写死一个日期的话，那个日期一旦成为"上周"，这条用例就会误报
        // （它曾经硬编码 2026-12-03，到 12-08 就红了 —— 测试也是在跟时间耦合）
        WeeklyReport report = service.getOrGenerate(1L, LocalDate.now());

        assertFalse(report.finalWeek());
        assertEquals(0, reportRepository.stored.size(), "本周还会变，不应落快照");
    }

    @Test
    @DisplayName("累计口径：容量求和、组数求和、训练天数按有组次的天算")
    void aggregatesWeek() {
        dailyStatRepository.points.put(LocalDate.of(2026, 11, 24),
                new TonnagePoint(LocalDate.of(2026, 11, 24), new BigDecimal("1200.50"), 12));
        dailyStatRepository.points.put(LocalDate.of(2026, 11, 26),
                new TonnagePoint(LocalDate.of(2026, 11, 26), new BigDecimal("800.00"), 8));
        // 有行但 0 组：不算训练天数
        dailyStatRepository.points.put(LocalDate.of(2026, 11, 27),
                new TonnagePoint(LocalDate.of(2026, 11, 27), BigDecimal.ZERO, 0));

        WeeklyReport report = service.getOrGenerate(1L, LocalDate.of(2026, 11, 23));

        assertEquals(0, new BigDecimal("2000.50").compareTo(report.payload().totalTonnage()));
        assertEquals(20, report.payload().totalSets());
        assertEquals(2, report.payload().trainingDays());
        assertEquals(LocalDate.of(2026, 11, 24), report.payload().bestDate());
    }

    @Test
    @DisplayName("缺下肢与背部：两条建议都出现（规则可复算）")
    void missingMusclesProduceAdvice() {
        dailyStatRepository.points.put(LocalDate.of(2026, 11, 24),
                new TonnagePoint(LocalDate.of(2026, 11, 24), new BigDecimal("500"), 10));
        dailyStatRepository.points.put(LocalDate.of(2026, 11, 25),
                new TonnagePoint(LocalDate.of(2026, 11, 25), new BigDecimal("500"), 10));
        queryRepository.muscles = List.of(new MuscleShare("CHEST", new BigDecimal("1000"), 20));

        WeeklyReport report = service.getOrGenerate(1L, LocalDate.of(2026, 11, 23));

        List<String> advice = report.payload().advice();
        assertTrue(advice.stream().anyMatch(a -> a.contains("下肢")), "应提示缺下肢：" + advice);
        assertTrue(advice.stream().anyMatch(a -> a.contains("背部")), "应提示缺背部：" + advice);
    }

    @Test
    @DisplayName("容量环比下降超过 10%：给出下降提示（不直接建议加量）")
    void tonnageDropAdvice() {
        LocalDate weekStart = LocalDate.of(2026, 11, 23);
        dailyStatRepository.points.put(weekStart, new TonnagePoint(weekStart, new BigDecimal("1000"), 10));
        dailyStatRepository.points.put(weekStart.plusDays(1),
                new TonnagePoint(weekStart.plusDays(1), new BigDecimal("1000"), 10));
        // 上周 4000，本周 2000 → 下降 50%
        dailyStatRepository.points.put(weekStart.minusWeeks(1),
                new TonnagePoint(weekStart.minusWeeks(1), new BigDecimal("4000"), 40));
        queryRepository.muscles = List.of(new MuscleShare("LEGS", new BigDecimal("2000"), 20),
                new MuscleShare("BACK", new BigDecimal("1000"), 10));

        WeeklyReport report = service.getOrGenerate(1L, weekStart);

        assertTrue(report.payload().advice().stream().anyMatch(a -> a.contains("下降")),
                "应提示容量下降：" + report.payload().advice());
    }

    @Test
    @DisplayName("完成率：计划 3 天完成 1 天 → 33.3%")
    void completionRate() {
        LocalDate weekStart = LocalDate.of(2026, 11, 23);
        dailyStatRepository.points.put(weekStart, new TonnagePoint(weekStart, new BigDecimal("900"), 9));
        queryRepository.progress = new WeeklyReportQueryRepository.PlanProgress(3, 1);

        WeeklyReport report = service.getOrGenerate(1L, weekStart);

        assertEquals(33.3, report.payload().completionRate(), 0.05);
        assertEquals(3, report.payload().plannedDays());
        assertEquals(1, report.payload().doneDays());
    }

    @Test
    @DisplayName("无计划时完成率为 null，而不是 0（0 会被误读成“一天没完成”）")
    void completionRateNullWithoutPlan() {
        queryRepository.progress = WeeklyReportQueryRepository.PlanProgress.empty();

        WeeklyReport report = service.getOrGenerate(1L, LocalDate.of(2026, 11, 23));

        assertNull(report.payload().completionRate());
    }

    @Test
    @DisplayName("定时任务：只为有数据的用户生成，重复执行不产生重复行（upsert）")
    void generateForAllIsIdempotent() {
        LocalDate weekStart = LocalDate.of(2026, 11, 23);
        reportRepository.activeMembers = List.of(1L, 2L);
        dailyStatRepository.points.put(weekStart, new TonnagePoint(weekStart, new BigDecimal("500"), 5));

        int first = service.generateForAll(weekStart);
        int second = service.generateForAll(weekStart);

        assertEquals(2, first);
        assertEquals(2, second);
        assertEquals(2, reportRepository.stored.size(), "upsert 不应产生重复行");
    }

    // ---------------------------------------------------------------
    // 测试替身
    // ---------------------------------------------------------------

    private static class FakeDailyStatRepository implements DailyStatRepository {

        private final Map<LocalDate, TonnagePoint> points = new HashMap<>();

        @Override
        public void addSet(Long memberId, LocalDate statDate, BigDecimal weightKg, int reps) {
            throw new UnsupportedOperationException("周报测试不写日聚合");
        }

        @Override
        public List<TonnagePoint> findRange(Long memberId, LocalDate from, LocalDate to) {
            List<TonnagePoint> result = new ArrayList<>();
            for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
                TonnagePoint p = points.get(d);
                if (p != null) {
                    result.add(p);
                }
            }
            return result;
        }
    }

    private static class FakeWeeklyReportRepository implements WeeklyReportRepository {

        private final Map<String, StoredWeeklyReport> stored = new HashMap<>();
        private List<Long> activeMembers = List.of();

        @Override
        public Optional<StoredWeeklyReport> findByMemberAndWeek(Long memberId, LocalDate weekStart) {
            return Optional.ofNullable(stored.get(memberId + "@" + weekStart));
        }

        @Override
        public void upsert(Long memberId, LocalDate weekStart, String payloadJson,
                           LocalDateTime generatedAt) {
            stored.put(memberId + "@" + weekStart,
                    new StoredWeeklyReport(weekStart, payloadJson, generatedAt));
        }

        @Override
        public List<Long> activeMembers(LocalDate from, LocalDate to) {
            return activeMembers;
        }
    }

    private static class FakeQueryRepository implements WeeklyReportQueryRepository {

        private List<MuscleShare> muscles = List.of();
        private PlanProgress progress = PlanProgress.empty();

        @Override
        public List<MuscleShare> muscleShares(Long memberId, LocalDate from, LocalDate to) {
            return muscles;
        }

        @Override
        public PlanProgress planProgress(Long memberId, LocalDate from, LocalDate to) {
            return progress;
        }
    }
}