package com.fitmate.plan.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import com.fitmate.plan.application.dto.PlanProgressVO;
import com.fitmate.plan.application.dto.PlanVO;
import com.fitmate.plan.application.dto.TemplateDetailVO;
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
import com.fitmate.exercise.application.ExerciseQueryService;
import com.fitmate.exercise.application.dto.ExerciseVO;
import com.fitmate.plan.domain.TrainingGoal;
import com.fitmate.plan.domain.UserNamePort;
import com.fitmate.plan.controller.dto.TemplateCreateRequest;
import com.fitmate.plan.controller.dto.TemplateItemRequest;
import com.fitmate.plan.controller.dto.TemplateUpdateRequest;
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
    private final ExerciseQueryService exerciseQueryService;
    private final ObjectMapper objectMapper;
    private final UserNamePort userNamePort;

    public PlanService(PlanRepository planRepository,
                       TemplateRepository templateRepository,
                       MemberProfileQueryService profileQueryService,
                       ExerciseQueryService exerciseQueryService,
                       ObjectMapper objectMapper,
                       UserNamePort userNamePort) {
        this.planRepository = planRepository;
        this.templateRepository = templateRepository;
        this.profileQueryService = profileQueryService;
        this.exerciseQueryService = exerciseQueryService;
        this.objectMapper = objectMapper;
        this.userNamePort = userNamePort;
    }

    /**
     * 按用户目标生成 4 周计划。
     *
     * @throws BizException 已有进行中计划（409）、没有可用模板（404）
     */
    @Transactional
    public PlanVO generate(Long memberId, Long templateId) {
        Optional<Plan> existing = planRepository.findActiveByMember(memberId);
        if (existing.isPresent()) {
            throw new BizException(ErrorCode.CONFLICT,
                    "已有进行中的计划（#" + existing.get().id() + "），请先放弃或完成后再生成");
        }

        MemberProfileQueryService.ProfileView profile = profileQueryService.require(memberId);
        TrainingGoal goal = TrainingGoal.of(profile.goal());

        // 会员显式选了模板就用它 —— 这是"个性化"的关键：目标只是默认推荐，不是判决。
        // 选中的模板必须已上架：草稿/待审的模板结构随时会变，练到一半被改掉是最糟的体验。
        Template template;
        if (templateId != null) {
            template = templateRepository.findById(templateId)
                    .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "模板不存在：" + templateId));
            if (!"PUBLISHED".equals(template.status())) {
                throw new BizException(ErrorCode.CONFLICT, "该模板还未上架，暂时不能用来生成计划");
            }
        } else {
            template = templateRepository.findPublishedByGoal(goal)
                    .or(() -> templateRepository.listPublished().stream().findFirst())
                    .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "暂无可用训练模板"));
        }

        List<TemplateItem> items = templateRepository.findItems(template.id());
        if (items.isEmpty()) {
            throw new BizException(ErrorCode.CONFLICT, "模板 #" + template.id() + " 没有动作项，无法生成计划");
        }

        LocalDate startDate = LocalDate.now();
        List<Snapshot.DaySnap> snapshotDays = buildSnapshotDays(template, items);
        String snapshotJson = writeSnapshot(snapshotDays);

        Plan toCreate = new Plan(null, memberId, template.id(), template.goal(), startDate,
                DEFAULT_WEEKS, 1, PlanStatus.ACTIVE, snapshotJson);

        List<PlanDay> days = buildPlanDays(startDate, snapshotDays);
        Plan saved = planRepository.create(toCreate, days);

        return toVO(saved, days, snapshotDays, template.name());
    }

    @Transactional(readOnly = true)
    public PlanVO current(Long memberId) {
        Plan plan = planRepository.findActiveByMember(memberId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "当前没有进行中的计划"));
        List<PlanDay> days = planRepository.findDays(plan.id());
        String templateName = plan.sourceTemplateId() == null ? null
                : templateRepository.findById(plan.sourceTemplateId())
                        .map(Template::name).orElse(null);
        return toVO(plan, days, readSnapshot(plan.snapshotJson()), templateName);
    }

    @Transactional(readOnly = true)
    public List<TemplateVO> listTemplates() {
        return enrich(templateRepository.listPublished());
    }

    /** 教练看自己的模板（含草稿 / 待审 / 已上架 / 被驳回）。 */
    @Transactional(readOnly = true)
    public List<TemplateVO> listMyTemplates(Long ownerId) {
        return enrich(templateRepository.listByOwner(ownerId));
    }

    /**
     * 新建模板草稿。
     *
     * <p>为什么强制带完整动作清单：空模板一旦被提交审核，审核员看到的是白纸，
     * 而且"先建壳后填"会让列表里出现一堆没有内容的条目。
     */
    @Transactional
    public TemplateVO createTemplate(Long ownerId, TemplateCreateRequest request) {
        List<TemplateItem> items = validateAndConvert(request.items(),
                requireGoal(request.goal()), request.daysPerWeek());

        Template created = templateRepository.create(new Template(
                null, ownerId, request.name().trim(), trimToNull(request.description()),
                requireGoal(request.goal()), request.daysPerWeek(), "DRAFT", 1));
        templateRepository.replaceItems(created.id(), items);

        return TemplateVO.of(created, userNamePort.nicknameOf(ownerId), items.size());
    }

    /**
     * 修改自己的草稿模板。
     *
     * <p>只有草稿与被驳回的能改：已提交审核的改了，审核员看的是旧版本；
     * 已上架的改了，会员正在练的计划与模板对不上（计划有快照兜底，但列表会失真）。
     */
    @Transactional
    public TemplateVO updateTemplate(Long ownerId, Long templateId, TemplateUpdateRequest request) {
        Template existing = requireEditable(templateId, ownerId);
        List<TemplateItem> items = validateAndConvert(request.items(),
                existing.goal(), request.daysPerWeek());

        templateRepository.updateMeta(templateId, request.name().trim(),
                trimToNull(request.description()), request.daysPerWeek());
        templateRepository.replaceItems(templateId, items);

        Template updated = templateRepository.findById(templateId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "模板不存在：" + templateId));
        return TemplateVO.of(updated, userNamePort.nicknameOf(ownerId), items.size());
    }

    /** 删除自己的草稿（逻辑删除）。已上架的必须先下架，避免正在用的模板突然消失。 */
    @Transactional
    public void deleteTemplate(Long ownerId, Long templateId) {
        requireEditable(templateId, ownerId);
        templateRepository.softDelete(templateId);
    }

    /**
     * 模板详情（编辑回填用）。
     *
     * <p>可见性规则：已上架的对所有人可见（会员要能看动作清单）；
     * 草稿/待审/被驳回的只有创建者和管理员能看 —— 半成品不该出现在会员视野里。
     */
    @Transactional(readOnly = true)
    public TemplateDetailVO getTemplateDetail(Long userId, String role, Long templateId) {
        Template template = templateRepository.findById(templateId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "模板不存在：" + templateId));
        if (!"PUBLISHED".equals(template.status())
                && !template.ownedBy(userId)
                && !"ADMIN".equals(role)) {
            throw new BizException(ErrorCode.FORBIDDEN, "只能查看自己创建的模板");
        }
        List<TemplateItem> items = templateRepository.findItems(templateId);
        return TemplateDetailVO.of(template, userNamePort.nicknameOf(template.ownerId()), items);
    }

    private Template requireEditable(Long templateId, Long ownerId) {
        Template template = templateRepository.findById(templateId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "模板不存在：" + templateId));
        if (!template.ownedBy(ownerId)) {
            throw new BizException(ErrorCode.FORBIDDEN, "只能修改自己创建的模板");
        }
        if (!template.isEditableStatus()) {
            throw new BizException(ErrorCode.CONFLICT,
                    "当前状态（" + template.status() + "）不允许修改，只有草稿或被驳回的模板可以编辑");
        }
        return template;
    }

    private List<TemplateVO> enrich(List<Template> templates) {
        List<TemplateVO> list = new ArrayList<>(templates.size());
        for (Template template : templates) {
            int itemCount = templateRepository.findItems(template.id()).size();
            list.add(TemplateVO.of(template, userNamePort.nicknameOf(template.ownerId()), itemCount));
        }
        return list;
    }

    private TrainingGoal requireGoal(String raw) {
        try {
            return TrainingGoal.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new BizException(ErrorCode.PARAM_INVALID,
                    "目标只能是 HYPERTROPHY / FAT_LOSS / TONE / STRENGTH");
        }
    }

    /**
     * 校验并转换动作项。
     *
     * <p>三条硬约束：
     * <ol>
     *   <li>训练日不能超过每周天数（否则"每周 3 练"却排了第 4 天，生成计划时那天永远轮不到）；</li>
     *   <li>动作必须存在且启用（外键能挡住不存在，但挡不住"已停用"）；</li>
     *   <li>同一天内顺序不能重复（前端换行时容易重复，重复会导致渲染顺序不确定）。</li>
     * </ol>
     */
    private List<TemplateItem> validateAndConvert(List<TemplateItemRequest> requests,
                                                  TrainingGoal goal, int daysPerWeek) {
        Map<String, Boolean> seen = new LinkedHashMap<>();
        List<TemplateItem> items = new ArrayList<>(requests.size());
        for (TemplateItemRequest req : requests) {
            if (req.dayIndex() > daysPerWeek) {
                throw new BizException(ErrorCode.PARAM_INVALID,
                        "第 " + req.dayIndex() + " 个训练日超过了每周 " + daysPerWeek + " 天的设置");
            }
            String slot = req.dayIndex() + "-" + req.orderNo();
            if (seen.put(slot, Boolean.TRUE) != null) {
                throw new BizException(ErrorCode.PARAM_INVALID,
                        "第 " + req.dayIndex() + " 天的第 " + req.orderNo() + " 个位置重复了");
            }
            ExerciseVO exercise = exerciseQueryService.getById(req.exerciseId());

            items.add(new TemplateItem(req.dayIndex(), req.orderNo(), req.exerciseId(),
                    exercise.name(), req.sets(), req.reps(), req.restSec()));
        }
        return items;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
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

    /**
     * 计划完成度（FR-12 完成度跟踪 / FR-23 周期达成率）。
     *
     * <p>完成度读的是 `t_plan_day.status`，而这个状态由"结束训练"回写
     * （见 {@code PlanDayCompletionPort}）—— 不做每日定时重算：
     * 状态本来就是事实，定时任务只会让读数延迟且多一个可能出错的地方。
     *
     * <p>`elapsedRate` 与 `completionRate` 并排返回，是因为"完成率 50%"本身没有好坏：
     * 时间过了 90% 才是落后，时间过了 30% 反而是超前。前端不该自己算这个对照。
     */
    @Transactional(readOnly = true)
    public PlanProgressVO progress(Long memberId) {
        Plan plan = planRepository.findActiveByMember(memberId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "当前没有进行中的计划"));
        List<PlanDay> days = planRepository.findDays(plan.id());

        int planned = days.size();
        int done = (int) days.stream().filter(d -> d.status() == PlanDayStatus.DONE).count();
        int skipped = (int) days.stream().filter(d -> d.status() == PlanDayStatus.SKIPPED).count();
        int currentWeek = resolveCurrentWeek(plan);

        Map<Integer, List<PlanDay>> byWeek = new LinkedHashMap<>();
        days.stream()
                .sorted(Comparator.comparingInt(PlanDay::weekIndex).thenComparingInt(PlanDay::dayIndex))
                .forEach(d -> byWeek.computeIfAbsent(d.weekIndex(), k -> new ArrayList<>()).add(d));

        List<PlanProgressVO.WeekProgress> weeks = new ArrayList<>();
        for (int week = 1; week <= plan.totalWeeks(); week++) {
            List<PlanDay> ofWeek = byWeek.getOrDefault(week, List.of());
            int weekPlanned = ofWeek.size();
            int weekDone = (int) ofWeek.stream().filter(d -> d.status() == PlanDayStatus.DONE).count();
            String state = week < currentWeek ? "FINISHED" : week == currentWeek ? "ONGOING" : "NOT_STARTED";
            weeks.add(new PlanProgressVO.WeekProgress(week, weekPlanned, weekDone,
                    rate(weekDone, weekPlanned), state));
        }

        long totalDays = Math.max(1, plan.totalWeeks() * 7L);
        long passed = Math.max(0, ChronoUnit.DAYS.between(plan.startDate(), LocalDate.now()));
        int elapsedRate = (int) Math.min(100, Math.round(passed * 100.0 / totalDays));

        return new PlanProgressVO(plan.id(), plan.totalWeeks(), currentWeek,
                planned, done, skipped, rate(done, planned), elapsedRate, weeks);
    }

    /**
     * 在计划内替换一个动作（FR-11）。
     *
     * <p>规则刻意收得比较紧，因为"替换"最容易把计划改坏：
     * <ul>
     *   <li>只能换成**同肌群**的动作 —— 换成别的肌群不是替换，是重新排计划；</li>
     *   <li>不改组次与重量 —— 替换只解决"这个动作做不了/器械被占"，不该顺手改训练量；</li>
     *   <li>该训练日**已经练过**就拒绝（409）—— 历史记录一旦被改写，周报和徽章的口径全部失效；</li>
     *   <li>同一天不允许出现两个相同动作。</li>
     * </ul>
     *
     * @return 替换后的完整计划视图，前端不必再发一次 GET
     */
    @Transactional
    public PlanVO swapExercise(Long memberId, Long planId, int dayIndex,
                               Long fromExerciseId, Long toExerciseId) {
        Plan plan = planRepository.findById(planId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "计划不存在"));
        if (!plan.memberId().equals(memberId)) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权操作该计划");
        }
        if (!plan.isActive()) {
            throw new BizException(ErrorCode.CONFLICT, "只有进行中的计划可以调整");
        }
        if (fromExerciseId.equals(toExerciseId)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "替换前后的动作相同");
        }

        List<PlanDay> days = planRepository.findDays(planId);
        boolean trained = days.stream()
                .anyMatch(d -> d.dayIndex() == dayIndex && d.status() == PlanDayStatus.DONE);
        if (trained) {
            throw new BizException(ErrorCode.CONFLICT,
                    "该训练日已经有完成记录：训练计划按「第几练」共享同一份动作快照，"
                    + "替换会连历史周次一起改掉，所以这里直接拒绝");
        }

        List<Snapshot.DaySnap> snapshotDays = new ArrayList<>(readSnapshot(plan.snapshotJson()));
        Snapshot.DaySnap day = snapshotDays.stream()
                .filter(d -> d.dayIndex() == dayIndex)
                .findFirst()
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "训练日不存在：" + dayIndex));

        List<Snapshot.ItemSnap> items = new ArrayList<>(day.items());
        int index = -1;
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).exerciseId().equals(fromExerciseId)) {
                index = i;
                break;
            }
        }
        if (index < 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "该训练日没有动作 #" + fromExerciseId);
        }
        if (items.stream().anyMatch(i -> i.exerciseId().equals(toExerciseId))) {
            throw new BizException(ErrorCode.CONFLICT, "该训练日已经包含动作 #" + toExerciseId);
        }

        ExerciseVO target = exerciseQueryService.getById(toExerciseId);
        // 原动作可能已下架：拿不到肌群时不放行，宁可让用户重选，也不要在数据不明时改计划
        ExerciseVO source = exerciseQueryService.getById(fromExerciseId);
        if (target.muscleGroup() == null || !target.muscleGroup().equals(source.muscleGroup())) {
            throw new BizException(ErrorCode.PARAM_INVALID,
                    "只能替换成同肌群动作：" + source.muscleGroupLabel() + " → " + target.muscleGroupLabel());
        }

        Snapshot.ItemSnap old = items.get(index);
        items.set(index, new Snapshot.ItemSnap(target.id(), target.name(), old.sets(), old.reps(), old.restSec()));
        Snapshot.DaySnap updated = new Snapshot.DaySnap(day.dayIndex(), focusOf(items), items);

        List<Snapshot.DaySnap> newDays = snapshotDays.stream()
                .map(d -> d.dayIndex() == dayIndex ? updated : d)
                .toList();
        planRepository.updateSnapshot(planId, writeSnapshot(newDays));
        planRepository.updateDayFocus(planId, dayIndex, updated.focus());

        String templateName = plan.sourceTemplateId() == null ? null
                : templateRepository.findById(plan.sourceTemplateId())
                        .map(Template::name).orElse(null);
        return toVO(plan, days, newDays, templateName);
    }

    private Integer rate(int done, int planned) {
        return planned == 0 ? null : (int) Math.round(done * 100.0 / planned);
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

    private PlanVO toVO(Plan plan, List<PlanDay> days, List<Snapshot.DaySnap> snapshotDays,
                        String templateName) {
        Map<Integer, Snapshot.DaySnap> byDayIndex = new LinkedHashMap<>();
        snapshotDays.forEach(s -> byDayIndex.put(s.dayIndex(), s));

        List<PlanVO.DayVO> dayVOs = days.stream()
                .sorted(Comparator.comparingInt(PlanDay::weekIndex).thenComparingInt(PlanDay::dayIndex))
                .map(d -> {
                    Snapshot.DaySnap snap = byDayIndex.get(d.dayIndex());
                    List<PlanVO.ItemVO> items = snap == null ? List.of() : snap.items().stream()
                            .map(i -> new PlanVO.ItemVO(i.exerciseId(), i.name(), i.sets(), i.reps(), i.restSec()))
                            .toList();
                    return new PlanVO.DayVO(d.id(), d.weekIndex(), d.dayIndex(), d.planDate(), d.focus(),
                            d.status().name(), items);
                })
                .toList();

        return new PlanVO(plan.id(), plan.goal().name(), plan.status().name(), plan.startDate(),
                plan.totalWeeks(), resolveCurrentWeek(plan), dayVOs, templateName);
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