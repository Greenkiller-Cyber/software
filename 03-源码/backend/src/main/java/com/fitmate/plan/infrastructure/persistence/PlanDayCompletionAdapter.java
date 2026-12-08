package com.fitmate.plan.infrastructure.persistence;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fitmate.execution.domain.PlanDayCompletionPort;
import com.fitmate.plan.domain.PlanDayStatus;
import org.springframework.stereotype.Component;

/**
 * 训练日完成回写：只有 PENDING 才改为 DONE。
 *
 * <p>为什么用带条件 UPDATE 而不是"先查再改"：并发下两个请求可能同时读到 PENDING，
 * 后写的覆盖先写的；把判断放进 `WHERE status = 'PENDING'` 后，数据库行锁保证只有一次生效，
 * 也不需要额外加锁。已 SKIPPED 的日子不会被"练了一次"覆盖成 DONE —— 跳过是用户的明确决定。
 */
@Component
public class PlanDayCompletionAdapter implements PlanDayCompletionPort {

    private final PlanDayMapper planDayMapper;

    public PlanDayCompletionAdapter(PlanDayMapper planDayMapper) {
        this.planDayMapper = planDayMapper;
    }

    @Override
    public void markDone(Long planDayId) {
        if (planDayId == null) {
            return;
        }
        planDayMapper.update(null, Wrappers.<PlanDayDO>lambdaUpdate()
                .eq(PlanDayDO::getId, planDayId)
                .eq(PlanDayDO::getStatus, PlanDayStatus.PENDING.name())
                .set(PlanDayDO::getStatus, PlanDayStatus.DONE.name()));
    }
}