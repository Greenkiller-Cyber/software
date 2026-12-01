package com.fitmate.plan.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import com.fitmate.plan.application.dto.PlanVO;
import com.fitmate.plan.application.dto.TemplateVO;
import com.fitmate.plan.domain.Plan;
import com.fitmate.plan.domain.PlanDay;
import com.fitmate.plan.domain.PlanDayStatus;
import com.fitmate.plan.domain.PlanRepository;
import com.fitmate.plan.domain.PlanStatus;
import com.fitmate.plan.domain.Template;
import com.fitmate.plan.domain.TemplateItem;
import com.fitmate.plan.domain.TemplateRepository;
import com.fitmate.account.application.MemberProfileQueryService;
import com.fitmate.plan.domain.TrainingGoal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 计划生成与查询。
 *
 * <p>三个关键取舍：
 * <ol>
 *   <li><b>快照而非引用</b>：生成时把模板结构序列化进 `t_plan.snapshot_json`。
 *       模板日后改版或下架，历史计划照样能渲染 —— 否则用户练到一半模板被下架，计划就打不开了。</li>
 *   <li><b>一周只生成一次</b>：同一用户只允许一个 ACTIVE 计划。这里先查一次给出友好提示，
 *       真正防并发靠 `uk_active_plan` 唯一索引（两个请求同时通过检查时，后插入的会失败）。</li>
 *   <li><b>训练日表仍单独落库</b>：动作明细进快照，但"第几周第几练、做了没有"是会变的状态，
 *       必须在表里，否则打卡无法回写。</li>
 * </ol>
 */
@Service
public class PlanService {

    /** 计划默认周期（周）。 */
    private static final int DEFAULT_WEEKS = 4;

    /** focus 字段宽度 VARCHAR(64)，中文按字符计，留出拼接余量。 */
    private static final int FOCUS_MAX = 60;

    private final PlanRepository planRepository;
    private final TemplateRepository templateRepository;
    private final MemberProfileQueryService profileQueryService;
    private final ObjectMapper objectMapper;

    public PlanService(PlanRepository planRepository,
                       TemplateRepository templateRepository,
                       MemberProfileQueryService profileQueryService,
                       ObjectMapper objectMapper) {
        this.planRepository = planRepository;
        this.templateRepository = templateRepository;
        this.profileQueryService = profileQueryService;
        this.objectMapper = objectMapper;
    }

    /**
     * 按用户目标生成 4 周计划。
     *
     * @throws BizException 已有进行中计划（409）、没有可用模板（404）
     */
    @Transactional
    public PlanVO generate(Long memberId) {
        Optional<Plan> existing = planRepository.findActiveByMember(memberId);
        if (existing.isPresent()) {
            throw new BizException(ErrorCode.CONFLICT,
                    "已有进行中的计划（#" + existing.get().id() + "），请先放弃或完成后再生成");
        }

        MemberProfileQueryService.ProfileView profile = profileQueryService.require(memberId);
        TrainingGoal goal = TrainingGoal.of(profile.goal());

        Template template = templateRepository.findPublishedByGoal(goal)
                .or(() -> templateRepository.listPublished().stream().findFirst())
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "暂无可用训练模板"));

        List<TemplateItem> items = templateRepository.findItems(template.id());
        if (items.isEmpty()) {
            throw new BizException(ErrorCode.CONFLICT, "模板 #" + template.id() + " 没有动作项，无法生成计划");
        }

        LocalDate startDate = LocalDate.now();
        List<Snapshot.DaySnap> snapshotDays = buildSnapshotDays(template, items);
        String snapshotJson = writeSnapshot(snapshotDays);

        Plan toCreate = new Plan(null, memberId, template.id(), goal, startDate,
                DEFAULT_WEEKS, 1, PlanStatus.ACTIVE, snapshotJson);

        List<PlanDay> days = buildPlanDays(startDate, snapshotDays);
        Plan saved = planRepository.create(toCreate, days);

        return toVO(saved, days, snapshotDays);
    }

    @Transactional(readOnly = true)
    public PlanVO current(Long memberId) {
        Plan plan = planRepository.findActiveByMember(memberId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "当前没有进行中的计划"));
        List<PlanDay> days = planRepository.findDays(plan.id());
        return toVO(plan, days, readSnapshot(plan.snapshotJson()));
    }

    @Transactional(readOnly = true)
    public List<TemplateVO> listTemplates() {
        return TemplateVO.of(templateRepository.listPublished());
    }

    /**
     * 放弃当前计划。只有 ACTIVE 可以放弃，重复放弃返回 409 —— 避免前端连点两次把状态改乱。
     */
    @Transactional
    public void abandon(Long memberId, Long planId) {
        Plan plan = planRepository.findById(planId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "计划不存在"));
        // 不属于自己的计划：不区分"不存在"与"没权限"，统一 403，避免探测他人计划 ID
        if (!plan.memberId().equals(memberId)) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权操作该计划");
        }
        if (!plan.isActive()) {
            throw new BizException(ErrorCode.CONFLICT, "只有进行中的计划可以放弃");
        }
        planRepository.markAborted(planId);
    }

    // ---------------------------------------------------------------- 内部

    private List<Snapshot.DaySnap> buildSnapshotDays(Template template, List<TemplateItem> items) {
        Map<Integer, List<TemplateItem>> byDay = new LinkedHashMap<>();
        items.stream()
                .sorted(Comparator.comparingInt(TemplateItem::dayIndex).thenComparingInt(TemplateItem::orderNo))
                .forEach(item -> byDay.computeIfAbsent(item.dayIndex(), k -> new ArrayList<>()).add(item));

        List<Snapshot.DaySnap> result = new ArrayList<>();
        int dayIndex = 1;
        for (Map.Entry<Integer, List<TemplateItem>> entry : byDay.entrySet()) {
            List<Snapshot.ItemSnap> itemSnaps = entry.getValue().stream()
                    .map(i -> new Snapshot.ItemSnap(i.exerciseId(), i.exerciseName(),
                            i.sets(), i.reps(), i.restSec()))
                    .toList();
            result.add(new Snapshot.DaySnap(dayIndex++, focusOf(itemSnaps), itemSnaps));
        }
        return result;
    }

    /** 训练重点取前两个动作名，既比"训练日 1"有信息量，又不会超长。 */
    private String focusOf(List<Snapshot.ItemSnap> items) {
        String focus = items.stream()
                .limit(2)
                .map(Snapshot.ItemSnap::name)
                .reduce((a, b) -> a + " · " + b)
                .orElse("训练");
        return focus.length() <= FOCUS_MAX ? focus : focus.substring(0, FOCUS_MAX);
    }

    private List<PlanDay> buildPlanDays(LocalDate startDate, List<Snapshot.DaySnap> snapshotDays) {
        List<PlanDay> days = new ArrayList<>();
        for (int week = 1; week <= DEFAULT_WEEKS; week++) {
            for (Snapshot.DaySnap snap : snapshotDays) {
                LocalDate date = startDate.plusWeeks(week - 1L).plusDays(snap.dayIndex() - 1L);
                days.add(new PlanDay(null, null, week, snap.dayIndex(), date, snap.focus(),
                        PlanDayStatus.PENDING));
            }
        }
        return days;
    }

    private PlanVO toVO(Plan plan, List<PlanDay> days, List<Snapshot.DaySnap> snapshotDays) {
        Map<Integer, Snapshot.DaySnap> byDayIndex = new LinkedHashMap<>();
        snapshotDays.forEach(s -> byDayIndex.put(s.dayIndex(), s));

        List<PlanVO.DayVO> dayVOs = days.stream()
                .sorted(Comparator.comparingInt(PlanDay::weekIndex).thenComparingInt(PlanDay::dayIndex))
                .map(d -> {
                    Snapshot.DaySnap snap = byDayIndex.get(d.dayIndex());
                    List<PlanVO.ItemVO> items = snap == null ? List.of() : snap.items().stream()
                            .map(i -> new PlanVO.ItemVO(i.exerciseId(), i.name(), i.sets(), i.reps(), i.restSec()))
                            .toList();
                    return new PlanVO.DayVO(d.weekIndex(), d.dayIndex(), d.planDate(), d.focus(),
                            d.status().name(), items);
                })
                .toList();

        return new PlanVO(plan.id(), plan.goal().name(), plan.status().name(), plan.startDate(),
                plan.totalWeeks(), resolveCurrentWeek(plan), dayVOs);
    }

    /** 当前周次按"起始日到今天过了几周"实时计算，不依赖定时任务回写，读的时候永远是对的。 */
    private int resolveCurrentWeek(Plan plan) {
        long passedDays = ChronoUnit.DAYS.between(plan.startDate(), LocalDate.now());
        if (passedDays < 0) {
            return 1;
        }
        long week = passedDays / 7 + 1;
        return (int) Math.min(Math.max(week, 1), plan.totalWeeks());
    }

    private String writeSnapshot(List<Snapshot.DaySnap> days) {
        try {
            return objectMapper.writeValueAsString(new Snapshot(days));
        } catch (JsonProcessingException e) {
            throw new BizException(ErrorCode.INTERNAL, "计划快照序列化失败");
        }
    }

    private List<Snapshot.DaySnap> readSnapshot(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            Snapshot snapshot = objectMapper.readValue(json, Snapshot.class);
            return snapshot.days() == null ? List.of() : snapshot.days();
        } catch (JsonProcessingException e) {
            // 快照损坏不应该让整个计划页挂掉：降级为空动作列表，页面仍可显示训练日与状态
            return List.of();
        }
    }
}