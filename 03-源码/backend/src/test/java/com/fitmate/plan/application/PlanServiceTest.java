package com.fitmate.plan.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitmate.account.application.MemberProfileQueryService;
import com.fitmate.account.domain.MemberProfile;
import com.fitmate.account.domain.MemberProfileRepository;
import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import com.fitmate.exercise.application.ExerciseQueryService;
import com.fitmate.exercise.domain.Equipment;
import com.fitmate.exercise.domain.Exercise;
import com.fitmate.exercise.domain.ExerciseRepository;
import com.fitmate.exercise.domain.MuscleGroup;
import com.fitmate.plan.application.dto.PlanProgressVO;
import com.fitmate.plan.application.dto.PlanVO;
import com.fitmate.plan.domain.Plan;
import com.fitmate.plan.domain.PlanDay;
import com.fitmate.plan.domain.PlanDayStatus;
import com.fitmate.plan.domain.PlanRepository;
import com.fitmate.plan.domain.PlanStatus;
import com.fitmate.plan.domain.Template;
import com.fitmate.plan.domain.TemplateItem;
import com.fitmate.plan.domain.TemplateRepository;
import com.fitmate.plan.domain.TrainingGoal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 计划生成的单元测试。
 *
 * <p>用**手写假仓储**而不是 Mockito：本机 JDK 21 上 Mockito 的字节码增强不可用（见用法日志第 6 条），
 * 手写假对象反而更直观 —— 测试能自己控制"已有 ACTIVE 计划""模板不存在"这类边界。
 */
class PlanServiceTest {

    private FakePlanRepository planRepository;
    private FakeTemplateRepository templateRepository;
    private FakeProfileRepository profileRepository;
    private FakeExerciseRepository exerciseRepository;
    private PlanService service;

    @BeforeEach
    void setUp() {
        planRepository = new FakePlanRepository();
        templateRepository = new FakeTemplateRepository();
        profileRepository = new FakeProfileRepository();
        exerciseRepository = new FakeExerciseRepository();
        MemberProfileQueryService profileQueryService = new MemberProfileQueryService(profileRepository);
        service = new PlanService(planRepository, templateRepository, profileQueryService,
                new ExerciseQueryService(exerciseRepository), new ObjectMapper());
    }

    @Test
    @DisplayName("生成计划：4 周 × 每周 3 练 = 12 个训练日，且动作来自模板快照")
    void generateBuildsFourWeeks() {
        templateRepository.template = Optional.of(new Template(1L, "增肌 · 上下肢分化", TrainingGoal.HYPERTROPHY, 3));
        templateRepository.items = List.of(
                new TemplateItem(1, 1, 1L, "杠铃卧推", 4, 8, 120),
                new TemplateItem(1, 2, 7L, "哑铃肩推", 3, 10, 90),
                new TemplateItem(2, 1, 5L, "深蹲", 4, 6, 180),
                new TemplateItem(3, 1, 4L, "杠铃划船", 4, 8, 120));

        PlanVO plan = service.generate(1L);

        assertNotNull(plan.id());
        assertEquals("ACTIVE", plan.status());
        assertEquals("HYPERTROPHY", plan.goal());
        assertEquals(4, plan.totalWeeks());
        assertEquals(12, plan.days().size(), "4 周 × 3 练应为 12 个训练日");
        assertEquals(1, plan.days().get(0).weekIndex());
        assertEquals(1, plan.days().get(0).dayIndex());
        assertEquals(LocalDate.now(), plan.days().get(0).planDate());
        assertEquals("杠铃卧推 · 哑铃肩推", plan.days().get(0).focus(), "训练重点取前两个动作名");
        assertEquals(2, plan.days().get(0).items().size());
        assertTrue(planRepository.created.snapshotJson().contains("杠铃卧推"),
                "快照里应包含动作名，模板下架后仍可渲染");
    }

    @Test
    @DisplayName("已有进行中计划：返回 409，而不是生成第二个")
    void generateRejectsExistingActivePlan() {
        planRepository.active = Optional.of(samplePlan(5L, PlanStatus.ACTIVE));

        BizException ex = assertThrows(BizException.class, () -> service.generate(1L));

        assertEquals(ErrorCode.CONFLICT, ex.getErrorCode());
        assertTrue(ex.getMessage().contains("#5"), "提示里带上已有计划的 ID，便于用户定位");
    }

    @Test
    @DisplayName("目标没有对应模板时：回退到任一已发布模板，而不是直接失败")
    void generateFallsBackToAnyTemplate() {
        profileRepository.goal = "STRENGTH";
        templateRepository.template = Optional.empty();
        templateRepository.published = List.of(new Template(9L, "减脂 · 全身循环", TrainingGoal.FAT_LOSS, 4));
        templateRepository.items = List.of(new TemplateItem(1, 1, 5L, "深蹲", 3, 15, 45));

        PlanVO plan = service.generate(1L);

        assertEquals(4, plan.days().size(), "每周 4 练 × 4 周");
        assertEquals(9L, planRepository.created.sourceTemplateId());
    }

    @Test
    @DisplayName("一个已发布模板都没有：404，提示明确")
    void generateThrowsWhenNoTemplateAtAll() {
        templateRepository.template = Optional.empty();
        templateRepository.published = List.of();

        BizException ex = assertThrows(BizException.class, () -> service.generate(1L));

        assertEquals(ErrorCode.NOT_FOUND, ex.getErrorCode());
        assertTrue(ex.getMessage().contains("模板"));
    }

    @Test
    @DisplayName("模板没有动作项：409，避免生成一堆空训练日")
    void generateThrowsWhenTemplateHasNoItems() {
        templateRepository.template = Optional.of(new Template(1L, "空模板", TrainingGoal.HYPERTROPHY, 3));
        templateRepository.items = List.of();

        BizException ex = assertThrows(BizException.class, () -> service.generate(1L));

        assertEquals(ErrorCode.CONFLICT, ex.getErrorCode());
    }

    @Test
    @DisplayName("放弃别人的计划：403，且不泄露计划是否存在")
    void abandonRejectsOtherMember() {
        planRepository.byId = Optional.of(samplePlan(7L, PlanStatus.ACTIVE));

        BizException ex = assertThrows(BizException.class, () -> service.abandon(2L, 7L));

        assertEquals(ErrorCode.FORBIDDEN, ex.getErrorCode());
        assertTrue(planRepository.abortedIds.isEmpty(), "越权时不应该产生任何写操作");
    }

    @Test
    @DisplayName("放弃非 ACTIVE 计划：409")
    void abandonRejectsFinishedPlan() {
        planRepository.byId = Optional.of(samplePlan(7L, PlanStatus.COMPLETED));

        BizException ex = assertThrows(BizException.class, () -> service.abandon(1L, 7L));

        assertEquals(ErrorCode.CONFLICT, ex.getErrorCode());
    }

    @Test
    @DisplayName("放弃自己的计划：状态置 ABORTED")
    void abandonMarksActivePlanAborted() {
        planRepository.byId = Optional.of(samplePlan(7L, PlanStatus.ACTIVE));

        service.abandon(1L, 7L);

        assertEquals(List.of(7L), planRepository.abortedIds);
    }

    @Test
    @DisplayName("当前没有计划：404")
    void currentThrowsWhenNoPlan() {
        BizException ex = assertThrows(BizException.class, () -> service.current(1L));
        assertEquals(ErrorCode.NOT_FOUND, ex.getErrorCode());
    }

    @Test
    @DisplayName("当前周次按起始日实时计算：第 10 天属于第 2 周")
    void currentComputesWeekFromStartDate() {
        Plan plan = new Plan(3L, 1L, 1L, TrainingGoal.HYPERTROPHY,
                LocalDate.now().minusDays(9), 4, 1, PlanStatus.ACTIVE,
                "{\"days\":[{\"dayIndex\":1,\"focus\":\"深蹲\",\"items\":[]}]}");
        planRepository.active = Optional.of(plan);
        planRepository.days = List.of(new PlanDay(1L, 3L, 1, 1, LocalDate.now().minusDays(9),
                "深蹲", com.fitmate.plan.domain.PlanDayStatus.PENDING));

        PlanVO vo = service.current(1L);

        assertEquals(2, vo.currentWeek(), "第 10 天应落在第 2 周");
        assertEquals(1, vo.days().size());
        assertEquals("深蹲", vo.days().get(0).focus());
    }

    @Test
    @DisplayName("完成度：按计划日状态统计，完成率与时间进度分开给")
    void progressCountsDoneDays() {
        Plan plan = new Plan(9L, 1L, 1L, TrainingGoal.HYPERTROPHY, LocalDate.now().minusDays(7),
                4, 2, PlanStatus.ACTIVE, "{\"days\":[]}");
        planRepository.active = Optional.of(plan);
        planRepository.days = new ArrayList<>(List.of(
                new PlanDay(1L, 9L, 1, 1, LocalDate.now().minusDays(7), "深蹲", PlanDayStatus.DONE),
                new PlanDay(2L, 9L, 1, 2, LocalDate.now().minusDays(6), "卧推", PlanDayStatus.SKIPPED),
                new PlanDay(3L, 9L, 2, 1, LocalDate.now(), "硬拉", PlanDayStatus.PENDING)));

        PlanProgressVO progress = service.progress(1L);

        assertEquals(3, progress.planned());
        assertEquals(1, progress.done());
        assertEquals(1, progress.skipped());
        assertEquals(33, progress.completionRate(), "1/3 四舍五入为 33%");
        assertEquals(2, progress.currentWeek());
        assertEquals(4, progress.weeks().size(), "周桶数量由 totalWeeks 决定，没有数据的周也要出现");
        assertEquals("FINISHED", progress.weeks().get(0).state());
        assertEquals("ONGOING", progress.weeks().get(1).state());
        assertEquals(50, progress.weeks().get(0).rate(), "第 1 周 1 完成 / 2 计划 = 50%");
    }

    @Test
    @DisplayName("没有进行中计划：完成度 404，而不是返回一堆 0")
    void progressWithoutPlan() {
        BizException e = assertThrows(BizException.class, () -> service.progress(1L));

        assertEquals(ErrorCode.NOT_FOUND, e.getErrorCode());
    }

    @Test
    @DisplayName("替换动作：同肌群可换，组次不变，快照与训练重点同步更新")
    void swapKeepsSetsAndRewritesSnapshot() {
        String snapshot = "{\"days\":[{\"dayIndex\":1,\"focus\":\"深蹲 · 腿举\","
                + "\"items\":[{\"exerciseId\":5,\"name\":\"深蹲\",\"sets\":4,\"reps\":6,\"restSec\":180},"
                + "{\"exerciseId\":6,\"name\":\"腿举\",\"sets\":3,\"reps\":12,\"restSec\":90}]}]}";
        planRepository.byId = Optional.of(new Plan(9L, 1L, 1L, TrainingGoal.HYPERTROPHY,
                LocalDate.now(), 4, 1, PlanStatus.ACTIVE, snapshot));
        planRepository.days = new ArrayList<>(List.of(
                new PlanDay(1L, 9L, 1, 1, LocalDate.now(), "深蹲 · 腿举", PlanDayStatus.PENDING)));
        exerciseRepository.put(5L, "深蹲", MuscleGroup.LEGS);
        exerciseRepository.put(6L, "腿举", MuscleGroup.LEGS);
        exerciseRepository.put(8L, "腿屈伸", MuscleGroup.LEGS);

        PlanVO vo = service.swapExercise(1L, 9L, 1, 6L, 8L);

        PlanVO.ItemVO swapped = vo.days().get(0).items().get(1);
        assertEquals("腿屈伸", swapped.name());
        assertEquals(3, swapped.sets(), "替换不改训练量");
        assertEquals(12, swapped.reps());
        assertTrue(planRepository.snapshot.contains("腿屈伸"), "快照必须同步，否则下次读又变回去");
        assertEquals("深蹲 · 腿屈伸", planRepository.focuses.get(1), "训练重点要跟着动作走");
    }

    @Test
    @DisplayName("替换动作：跨肌群拒绝（换成别的肌群不是替换，是重新排计划）")
    void swapRejectsOtherMuscleGroup() {
        planRepository.byId = Optional.of(new Plan(9L, 1L, 1L, TrainingGoal.HYPERTROPHY,
                LocalDate.now(), 4, 1, PlanStatus.ACTIVE,
                "{\"days\":[{\"dayIndex\":1,\"focus\":\"深蹲\",\"items\":"
                        + "[{\"exerciseId\":5,\"name\":\"深蹲\",\"sets\":4,\"reps\":6,\"restSec\":180}]}]}"));
        planRepository.days = new ArrayList<>(List.of(
                new PlanDay(1L, 9L, 1, 1, LocalDate.now(), "深蹲", PlanDayStatus.PENDING)));
        exerciseRepository.put(5L, "深蹲", MuscleGroup.LEGS);
        exerciseRepository.put(1L, "杠铃卧推", MuscleGroup.CHEST);

        BizException e = assertThrows(BizException.class,
                () -> service.swapExercise(1L, 9L, 1, 5L, 1L));

        assertEquals(ErrorCode.PARAM_INVALID, e.getErrorCode());
    }

    @Test
    @DisplayName("替换动作：该训练日已经练过则 409（不许改历史）")
    void swapRejectsTrainedDay() {
        planRepository.byId = Optional.of(new Plan(9L, 1L, 1L, TrainingGoal.HYPERTROPHY,
                LocalDate.now(), 4, 2, PlanStatus.ACTIVE,
                "{\"days\":[{\"dayIndex\":1,\"focus\":\"深蹲\",\"items\":"
                        + "[{\"exerciseId\":5,\"name\":\"深蹲\",\"sets\":4,\"reps\":6,\"restSec\":180}]}]}"));
        planRepository.days = new ArrayList<>(List.of(
                new PlanDay(1L, 9L, 1, 1, LocalDate.now(), "深蹲", PlanDayStatus.DONE)));
        exerciseRepository.put(5L, "深蹲", MuscleGroup.LEGS);
        exerciseRepository.put(8L, "腿屈伸", MuscleGroup.LEGS);

        BizException e = assertThrows(BizException.class,
                () -> service.swapExercise(1L, 9L, 1, 5L, 8L));

        assertEquals(ErrorCode.CONFLICT, e.getErrorCode());
        assertEquals(null, planRepository.snapshot, "拒绝时不应写入快照");
    }

    @Test
    @DisplayName("替换动作：别人的计划 403；不在计划里的动作 404")
    void swapChecksOwnershipAndTarget() {
        planRepository.byId = Optional.of(new Plan(9L, 2L, 1L, TrainingGoal.HYPERTROPHY,
                LocalDate.now(), 4, 1, PlanStatus.ACTIVE,
                "{\"days\":[{\"dayIndex\":1,\"focus\":\"深蹲\",\"items\":"
                        + "[{\"exerciseId\":5,\"name\":\"深蹲\",\"sets\":4,\"reps\":6,\"restSec\":180}]}]}"));
        planRepository.days = new ArrayList<>(List.of(
                new PlanDay(1L, 9L, 1, 1, LocalDate.now(), "深蹲", PlanDayStatus.PENDING)));

        assertEquals(ErrorCode.FORBIDDEN, assertThrows(BizException.class,
                () -> service.swapExercise(1L, 9L, 1, 5L, 8L)).getErrorCode());

        planRepository.byId = Optional.of(new Plan(9L, 1L, 1L, TrainingGoal.HYPERTROPHY,
                LocalDate.now(), 4, 1, PlanStatus.ACTIVE,
                "{\"days\":[{\"dayIndex\":1,\"focus\":\"深蹲\",\"items\":"
                        + "[{\"exerciseId\":5,\"name\":\"深蹲\",\"sets\":4,\"reps\":6,\"restSec\":180}]}]}"));
        exerciseRepository.put(5L, "深蹲", MuscleGroup.LEGS);

        assertEquals(ErrorCode.NOT_FOUND, assertThrows(BizException.class,
                () -> service.swapExercise(1L, 9L, 1, 77L, 8L)).getErrorCode());
    }

    // ---------------------------------------------------------------- 假对象

    private static Plan samplePlan(Long id, PlanStatus status) {
        return new Plan(id, 1L, 1L, TrainingGoal.HYPERTROPHY, LocalDate.now(), 4, 1, status,
                "{\"days\":[]}");
    }

    private static class FakePlanRepository implements PlanRepository {
        Optional<Plan> active = Optional.empty();
        Optional<Plan> byId = Optional.empty();
        List<PlanDay> days = new ArrayList<>();
        Plan created;
        final List<Long> abortedIds = new ArrayList<>();
        final Map<Long, PlanStatus> statuses = new HashMap<>();
        private long seq = 100L;
        String snapshot;
        final Map<Integer, String> focuses = new HashMap<>();

        @Override
        public Optional<Plan> findActiveByMember(Long memberId) {
            return active;
        }

        @Override
        public Optional<Plan> findById(Long planId) {
            return byId;
        }

        @Override
        public Plan create(Plan plan, List<PlanDay> dayList) {
            this.created = plan;
            this.days = dayList;
            long id = seq++;
            return new Plan(id, plan.memberId(), plan.sourceTemplateId(), plan.goal(),
                    plan.startDate(), plan.totalWeeks(), plan.currentWeek(), plan.status(),
                    plan.snapshotJson());
        }

        @Override
        public List<PlanDay> findDays(Long planId) {
            return days;
        }

        @Override
        public void markAborted(Long planId) {
            abortedIds.add(planId);
            statuses.put(planId, PlanStatus.ABORTED);
        }

        @Override
        public void updateStatus(Long planId, PlanStatus status) {
            statuses.put(planId, status);
        }

        @Override
        public void updateSnapshot(Long planId, String snapshotJson) {
            this.snapshot = snapshotJson;
        }

        @Override
        public void updateDayFocus(Long planId, int dayIndex, String focus) {
            this.focuses.put(dayIndex, focus);
        }
    }

    private static class FakeTemplateRepository implements TemplateRepository {
        Optional<Template> template = Optional.empty();
        List<Template> published = new ArrayList<>();
        List<TemplateItem> items = new ArrayList<>();

        @Override
        public Optional<Template> findPublishedByGoal(TrainingGoal goal) {
            return template;
        }

        @Override
        public List<Template> listPublished() {
            return published;
        }

        @Override
        public List<TemplateItem> findItems(Long templateId) {
            return items;
        }
    }

    private static class FakeExerciseRepository implements ExerciseRepository {
        private final Map<Long, Exercise> byId = new HashMap<>();

        void put(Long id, String name, MuscleGroup group) {
            byId.put(id, new Exercise(id, name, group, Equipment.BARBELL, 2, null, null));
        }

        @Override
        public List<Exercise> findEnabled(MuscleGroup muscleGroup, Equipment equipment) {
            return new ArrayList<>(byId.values());
        }

        @Override
        public Optional<Exercise> findById(Long id) {
            return Optional.ofNullable(byId.get(id));
        }
    }

    private static class FakeProfileRepository implements MemberProfileRepository {
        String goal = "HYPERTROPHY";

        @Override
        public void createDefault(Long memberId) {
            // 本测试不涉及注册流程
        }

        @Override
        public Optional<MemberProfile> find(Long memberId) {
            return Optional.of(new MemberProfile(memberId, BigDecimal.valueOf(178),
                    BigDecimal.valueOf(72), BigDecimal.ONE, goal, 7, "NONE"));
        }
    }
}