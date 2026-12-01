package com.fitmate.plan.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitmate.account.application.MemberProfileQueryService;
import com.fitmate.account.domain.MemberProfile;
import com.fitmate.account.domain.MemberProfileRepository;
import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import com.fitmate.plan.application.dto.PlanVO;
import com.fitmate.plan.domain.Plan;
import com.fitmate.plan.domain.PlanDay;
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
    private PlanService service;

    @BeforeEach
    void setUp() {
        planRepository = new FakePlanRepository();
        templateRepository = new FakeTemplateRepository();
        profileRepository = new FakeProfileRepository();
        MemberProfileQueryService profileQueryService = new MemberProfileQueryService(profileRepository);
        service = new PlanService(planRepository, templateRepository, profileQueryService,
                new ObjectMapper());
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