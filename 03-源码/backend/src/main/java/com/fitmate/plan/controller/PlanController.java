package com.fitmate.plan.controller;

import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import com.fitmate.common.Result;
import com.fitmate.common.security.CurrentUser;
import com.fitmate.common.security.RequestContext;
import com.fitmate.plan.application.PlanService;
import com.fitmate.plan.application.dto.PlanProgressVO;
import com.fitmate.plan.application.dto.PlanVO;
import com.fitmate.plan.application.dto.TemplateVO;
import com.fitmate.plan.controller.dto.SwapExerciseRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

import java.util.List;

/**
 * 训练计划接口。
 *
 * <p>身份一律取自 {@link RequestContext}：路径里只有 planId，没有 memberId ——
 * 这样前端无法"换个 ID 看看别人的计划"，越权在 application 层判定。
 */
@RestController
@RequestMapping("/api/v1")
public class PlanController {

    private final PlanService planService;

    public PlanController(PlanService planService) {
        this.planService = planService;
    }

    /**
     * 按档案目标自动生成 4 周计划。已有进行中计划时返回 409。
     */
    @PostMapping("/plans")
    public Result<PlanVO> generate() {
        CurrentUser user = RequestContext.current();
        requireMember(user);
        return Result.ok(planService.generate(user.userId()));
    }

    /**
     * 当前进行中的计划（含全部训练日与动作）。
     */
    @GetMapping("/plans/current")
    public Result<PlanVO> current() {
        CurrentUser user = RequestContext.current();
        requireMember(user);
        return Result.ok(planService.current(user.userId()));
    }

    /**
     * 计划完成度（FR-12 / FR-23）：整体完成率 + 逐周达成率 + 时间进度对照。
     */
    @GetMapping("/plans/current/progress")
    public Result<PlanProgressVO> progress() {
        CurrentUser user = RequestContext.current();
        requireMember(user);
        return Result.ok(planService.progress(user.userId()));
    }

    /**
     * 替换计划内的一个动作（FR-11）。只能换成同肌群动作；训练日已练过则 409。
     */
    @PostMapping("/plans/{planId}/swap")
    public Result<PlanVO> swap(@PathVariable Long planId, @Valid @RequestBody SwapExerciseRequest request) {
        CurrentUser user = RequestContext.current();
        requireMember(user);
        return Result.ok(planService.swapExercise(user.userId(), planId,
                request.dayIndex(), request.fromExerciseId(), request.toExerciseId()));
    }

    /**
     * 放弃计划。只能放弃自己的、且状态为 ACTIVE 的计划。
     */
    @PostMapping("/plans/{planId}/abandon")
    public Result<Void> abandon(@PathVariable Long planId) {
        CurrentUser user = RequestContext.current();
        requireMember(user);
        planService.abandon(user.userId(), planId);
        return Result.ok(null);
    }

    /**
     * 已发布模板列表（用于"换一个模板"）。
     */
    @GetMapping("/templates")
    public Result<List<TemplateVO>> templates() {
        return Result.ok(planService.listTemplates());
    }

    /**
     * 只有会员能生成计划：教练给会员排计划属于"教练服务"模块，走的是另一条授权链，
     * 这里直接拒绝而不是静默忽略，免得教练以为生成成功了。
     */
    private void requireMember(CurrentUser user) {
        if (user == null || !"MEMBER".equals(user.role())) {
            throw new BizException(ErrorCode.FORBIDDEN, "只有会员可以管理自己的训练计划");
        }
    }
}