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
import com.fitmate.plan.application.dto.TemplateVO;
import com.fitmate.plan.controller.dto.TemplateCreateRequest;
import com.fitmate.plan.controller.dto.TemplateItemRequest;
import com.fitmate.plan.controller.dto.TemplateUpdateRequest;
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
                new ExerciseQueryService(exerciseRepository), new ObjectMapper(),
                userId -> "教练" + userId);
    }

    @Test
    @DisplayName("生成计划：4 周 × 每周 3 练 = 12 个训练日，且动作来自模板快照")
    void generateBuildsFourWeeks() {
        templateRepository.template = Optional.of(new Template(1L, 10L, "增肌 · 上下肢分化", "四天上下肢分化", TrainingGoal.HYPERTROPHY, 3, "PUBLISHED", 1));
        templateRepository.items = List.of(
                new TemplateItem(1, 1, 1L, "杠铃卧推", 4, 8, 120),
                new TemplateItem(1, 2, 7L, "哑铃肩推", 3, 10, 90),
                new TemplateItem(2, 1, 5L, "深蹲", 4, 6, 180),
                new TemplateItem(3, 1, 4L, "杠铃划船", 4, 8, 120));

        PlanVO plan = service.generate(1L, null);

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

        BizException ex = assertThrows(BizException.class, () -> service.generate(1L, null));

        assertEquals(ErrorCode.CONFLICT, ex.getErrorCode());
        assertTrue(ex.getMessage().contains("#5"), "提示里带上已有计划的 ID，便于用户定位");
    }

    @Test
    @DisplayName("目标没有对应模板时：回退到任一已发布模板，而不是直接失败")
    void generateFallsBackToAnyTemplate() {
        profileRepository.goal = "STRENGTH";
        templateRepository.template = Optional.empty();
        templateRepository.published = List.of(new Template(9L, 11L, "减脂 · 全身循环", "高组次循环", TrainingGoal.FAT_LOSS, 4, "PUBLISHED", 1));
        templateRepository.items = List.of(new TemplateItem(1, 1, 5L, "深蹲", 3, 15, 45));

        PlanVO plan = service.generate(1L, null);

        assertEquals(4, plan.days().size(), "每周 4 练 × 4 周");
        assertEquals(9L, planRepository.created.sourceTemplateId());
    }

    @Test
    @DisplayName("一个已发布模板都没有：404，提示明确")
    void generateThrowsWhenNoTemplateAtAll() {
        templateRepository.template = Optional.empty();
        templateRepository.published = List.of();

        BizException ex = assertThrows(BizException.class, () -> service.generate(1L, null));

        assertEquals(ErrorCode.NOT_FOUND, ex.getErrorCode());
        assertTrue(ex.getMessage().contains("模板"));
    }

    @Test
    @DisplayName("模板没有动作项：409，避免生成一堆空训练日")
    void generateThrowsWhenTemplateHasNoItems() {
        templateRepository.template = Optional.of(new Template(1L, 10L, "空模板", null, TrainingGoal.HYPERTROPHY, 3, "PUBLISHED", 1));
        templateRepository.items = List.of();

        BizException ex = assertThrows(BizException.class, () -> service.generate(1L, null));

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

    @Test
    @DisplayName("选了模板就用模板：档案是增肌，选减脂模板也按减脂生成")
    void generateUsesChosenTemplate() {
        templateRepository.published = List.of(
                new Template(1L, 10L, "增肌·上下肢分化", null,
                        TrainingGoal.HYPERTROPHY, 4, "PUBLISHED", 1),
                new Template(9L, 11L, "减脂·HIIT 循环", "高组次短休息",
                        TrainingGoal.FAT_LOSS, 4, "PUBLISHED", 1));
        templateRepository.all = new ArrayList<>(templateRepository.published);
        templateRepository.items = List.of(
                new TemplateItem(1, 1, 5L, "深蹲", 4, 15, 45),
                new TemplateItem(2, 1, 1L, "杠铃卧推", 4, 15, 45),
                new TemplateItem(3, 1, 4L, "杠铃划船", 4, 15, 45),
                new TemplateItem(4, 1, 11L, "平板支撑", 3, 60, 30));

        PlanVO plan = service.generate(1L, 9L);

        assertEquals(9L, planRepository.created.sourceTemplateId(), "取的是会员点的那套");
        assertEquals("FAT_LOSS", plan.goal(), "计划目标跟着模板走，而不是档案目标");
        assertEquals(16, plan.days().size(), "每周 4 练 × 4 周");
    }

    @Test
    @DisplayName("选了未上架模板：409，避免练到一半模板被改")
    void generateRejectsUnpublishedTemplate() {
        templateRepository.all = new ArrayList<>(List.of(
                new Template(30L, 10L, "草稿模板", null, TrainingGoal.STRENGTH, 3, "DRAFT", 1)));
        templateRepository.items = List.of(new TemplateItem(1, 1, 5L, "深蹲", 3, 5, 180));

        BizException ex = assertThrows(BizException.class, () -> service.generate(1L, 30L));

        assertEquals(ErrorCode.CONFLICT, ex.getErrorCode());
    }

    @Test
    @DisplayName("教练新建模板：落到 DRAFT，动作项整体写入")
    void createTemplateSavesDraftWithItems() {
        exerciseRepository.put(1L, "杠铃卧推", MuscleGroup.CHEST);

        TemplateVO vo = service.createTemplate(10L, new TemplateCreateRequest(
                "我的增肌模板", "适合新手", "HYPERTROPHY", 3,
                List.of(new TemplateItemRequest(1, 1, 1L, 4, 8, 120))));

        assertEquals("DRAFT", vo.status(), "新建只能是草稿，上架要走审核");
        assertEquals("教练10", vo.ownerName(), "列表要显示创建者名字");
        assertEquals(1, vo.itemCount());
        assertEquals(1, templateRepository.items.size(), "动作项被整体写入");
    }

    @Test
    @DisplayName("已上架不能改（409）、别人的不能改（403）")
    void updateTemplateChecksStatusAndOwnership() {
        TemplateUpdateRequest req = new TemplateUpdateRequest("新名字", null, 3,
                List.of(new TemplateItemRequest(1, 1, 1L, 3, 10, 90)));

        templateRepository.all = new ArrayList<>(List.of(
                new Template(1L, 10L, "已上架", null, TrainingGoal.HYPERTROPHY, 3, "PUBLISHED", 1)));
        BizException published = assertThrows(BizException.class,
                () -> service.updateTemplate(10L, 1L, req));
        assertEquals(ErrorCode.CONFLICT, published.getErrorCode());

        templateRepository.all = new ArrayList<>(List.of(
                new Template(2L, 11L, "别人的草稿", null, TrainingGoal.HYPERTROPHY, 3, "DRAFT", 1)));
        BizException foreign = assertThrows(BizException.class,
                () -> service.updateTemplate(10L, 2L, req));
        assertEquals(ErrorCode.FORBIDDEN, foreign.getErrorCode());
    }

    @Test
    @DisplayName("训练日超过每周天数：参数错误，而不是生成时少一天")
    void createTemplateRejectsDayIndexBeyondDaysPerWeek() {
        exerciseRepository.put(1L, "杠铃卧推", MuscleGroup.CHEST);

        BizException ex = assertThrows(BizException.class, () -> service.createTemplate(10L,
                new TemplateCreateRequest("模板", null, "HYPERTROPHY", 3,
                        List.of(new TemplateItemRequest(4, 1, 1L, 3, 10, 90)))));

        assertEquals(ErrorCode.PARAM_INVALID, ex.getErrorCode());
    }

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
        List<Template> all = new ArrayList<>();
        Template created;
        Long deletedId;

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

        @Override
        public Optional<Template> findById(Long templateId) {
            return all.stream().filter(t -> templateId.equals(t.id())).findFirst()
                    .or(() -> published.stream().filter(t -> templateId.equals(t.id())).findFirst())
                    .or(() -> template.filter(t -> templateId.equals(t.id())));
        }

        @Override
        public List<Template> listByOwner(Long ownerId) {
            List<Template> result = new ArrayList<>(all.stream()
                    .filter(t -> ownerId.equals(t.ownerId())).toList());
            if (result.isEmpty()) {
                result.addAll(published.stream().filter(t -> ownerId.equals(t.ownerId())).toList());
            }
            return result;
        }

        @Override
        public Template create(Template t) {
            Template saved = new Template(100L, t.ownerId(), t.name(), t.description(),
                    t.goal(), t.daysPerWeek(), t.status(), 1);
            created = saved;
            all.add(saved);
            return saved;
        }

        @Override
        public void updateMeta(Long templateId, String name, String description, int daysPerWeek) {
            // 测试只关心动作项是否被整体替换，元信息不落库
        }

        @Override
        public void replaceItems(Long templateId, List<TemplateItem> newItems) {
            items = new ArrayList<>(newItems);
        }

        @Override
        public void softDelete(Long templateId) {
            deletedId = templateId;
        }
    }

    private static class FakeExerciseRepository implements ExerciseRepository {
        private final Map<Long, Exercise> byId = new HashMap<>();

        void put(Long id, String name, MuscleGroup group) {
            byId.put(id, new Exercise(id, name, group, Equipment.BARBELL, 2, null, null, true));
        }

        @Override
        public List<Exercise> findEnabled(MuscleGroup muscleGroup, Equipment equipment) {
            return new ArrayList<>(byId.values());
        }

        @Override
        public List<Exercise> findAll(MuscleGroup muscleGroup, Equipment equipment) {
            return new ArrayList<>(byId.values());
        }

        @Override
        public Optional<Exercise> findById(Long id) {
            return Optional.ofNullable(byId.get(id));
        }

        @Override
        public Optional<Exercise> findByName(String name) {
            return byId.values().stream().filter(e -> e.name().equals(name)).findFirst();
        }

        @Override
        public Exercise create(Exercise exercise) {
            Long id = (long) (byId.size() + 1);
            Exercise saved = new Exercise(id, exercise.name(), exercise.muscleGroup(),
                    exercise.equipment(), exercise.difficulty(), exercise.demoUrl(), exercise.tips(),
                    exercise.enabled());
            byId.put(id, saved);
            return saved;
        }

        @Override
        public void update(Exercise exercise) {
            byId.put(exercise.id(), exercise);
        }

        @Override
        public void disable(Long id) {
            byId.remove(id);
        }

        @Override
        public void enable(Long id) {
            // 假仓储不维护启用状态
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