package com.fitmate.plan.infrastructure.persistence;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fitmate.plan.domain.Plan;
import com.fitmate.plan.domain.PlanDay;
import com.fitmate.plan.domain.PlanDayStatus;
import com.fitmate.plan.domain.PlanRepository;
import com.fitmate.plan.domain.PlanStatus;
import com.fitmate.plan.domain.TrainingGoal;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 计划仓储实现。
 *
 * <p>生成计划要写 1 个头 + N 个训练日：用 MyBatis-Plus 的批量 insert 会拼一条超长 SQL，
 * 这里逐条插入 —— 一次计划最多 4 周 × 5 练 = 20 条，量小且更利于定位某一条失败。
 */
@Repository
public class PlanRepositoryImpl implements PlanRepository {

    private final PlanMapper planMapper;
    private final PlanDayMapper planDayMapper;

    public PlanRepositoryImpl(PlanMapper planMapper, PlanDayMapper planDayMapper) {
        this.planMapper = planMapper;
        this.planDayMapper = planDayMapper;
    }

    @Override
    public Optional<Plan> findActiveByMember(Long memberId) {
        PlanDO d = planMapper.selectOne(Wrappers.<PlanDO>lambdaQuery()
                .eq(PlanDO::getMemberId, memberId)
                .eq(PlanDO::getStatus, PlanStatus.ACTIVE.name())
                .last("LIMIT 1"));
        return Optional.ofNullable(d).map(this::toDomain);
    }

    @Override
    public Optional<Plan> findById(Long planId) {
        return Optional.ofNullable(planMapper.selectById(planId)).map(this::toDomain);
    }

    @Override
    public Plan create(Plan plan, List<PlanDay> days) {
        PlanDO d = new PlanDO();
        d.setMemberId(plan.memberId());
        d.setSourceTemplateId(plan.sourceTemplateId());
        d.setSnapshotJson(plan.snapshotJson());
        d.setGoal(plan.goal() == null ? TrainingGoal.HYPERTROPHY.name() : plan.goal().name());
        d.setStartDate(plan.startDate());
        d.setTotalWeeks(plan.totalWeeks());
        d.setCurrentWeek(plan.currentWeek());
        d.setStatus(plan.status().name());
        planMapper.insert(d);

        for (PlanDay day : days) {
            PlanDayDO row = new PlanDayDO();
            row.setPlanId(d.getId());
            row.setWeekIndex(day.weekIndex());
            row.setDayIndex(day.dayIndex());
            row.setPlanDate(day.planDate());
            row.setFocus(day.focus());
            row.setStatus(day.status().name());
            planDayMapper.insert(row);
        }
        return new Plan(d.getId(), d.getMemberId(), d.getSourceTemplateId(),
                TrainingGoal.of(d.getGoal()), d.getStartDate(), d.getTotalWeeks(),
                d.getCurrentWeek(), PlanStatus.valueOf(d.getStatus()), d.getSnapshotJson());
    }

    @Override
    public List<PlanDay> findDays(Long planId) {
        return planDayMapper.selectList(Wrappers.<PlanDayDO>lambdaQuery()
                        .eq(PlanDayDO::getPlanId, planId)
                        .orderByAsc(PlanDayDO::getWeekIndex)
                        .orderByAsc(PlanDayDO::getDayIndex))
                .stream()
                .map(d -> new PlanDay(d.getId(), d.getPlanId(), d.getWeekIndex(), d.getDayIndex(),
                        d.getPlanDate(), d.getFocus(), PlanDayStatus.valueOf(d.getStatus())))
                .toList();
    }

    @Override
    public void markAborted(Long planId) {
        updateStatus(planId, PlanStatus.ABORTED);
    }

    @Override
    public void updateSnapshot(Long planId, String snapshotJson) {
        planMapper.update(null, Wrappers.<PlanDO>lambdaUpdate()
                .eq(PlanDO::getId, planId)
                .set(PlanDO::getSnapshotJson, snapshotJson));
    }

    @Override
    public void updateDayFocus(Long planId, int dayIndex, String focus) {
        planDayMapper.update(null, Wrappers.<PlanDayDO>lambdaUpdate()
                .eq(PlanDayDO::getPlanId, planId)
                .eq(PlanDayDO::getDayIndex, dayIndex)
                .set(PlanDayDO::getFocus, focus));
    }

    @Override
    public void updateStatus(Long planId, PlanStatus status) {
        PlanDO update = new PlanDO();
        update.setId(planId);
        update.setStatus(status.name());
        planMapper.updateById(update);
    }

    private Plan toDomain(PlanDO d) {
        return new Plan(d.getId(), d.getMemberId(), d.getSourceTemplateId(),
                TrainingGoal.of(d.getGoal()), d.getStartDate(), d.getTotalWeeks(),
                d.getCurrentWeek(), PlanStatus.valueOf(d.getStatus()), d.getSnapshotJson());
    }
}