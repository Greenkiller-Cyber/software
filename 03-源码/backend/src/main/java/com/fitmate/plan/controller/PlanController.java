package com.fitmate.plan.controller;

import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import com.fitmate.common.Result;
import com.fitmate.common.security.CurrentUser;
import com.fitmate.common.security.RequestContext;
import com.fitmate.plan.application.PlanService;
import com.fitmate.plan.application.dto.PlanProgressVO;
import com.fitmate.plan.application.dto.PlanVO;
import com.fitmate.plan.application.dto.TemplateDetailVO;
import com.fitmate.plan.application.dto.TemplateVO;
import com.fitmate.plan.controller.dto.SwapExerciseRequest;
import com.fitmate.plan.controller.dto.TemplateCreateRequest;
import com.fitmate.plan.controller.dto.TemplateUpdateRequest;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

import java.util.List;

/**
 * 训练计划与模板接口。
 *
 * <p>身份一律取自 {@link RequestContext}：路径里只有 planId / templateId，没有 memberId ——
 * 这样前端无法"换个 ID 看看别人的计划"，越权在 application 层判定。
 *
 * <p>模板的读接口对所有登录用户开放（会员要选模板），写接口只给教练与管理员。
 */
@RestController
@RequestMapping("/api/v1")
public class PlanController {

    private final PlanService planService;

    public PlanController(PlanService planService) {
        this.planService = planService;
    }

    /**
     * 生成 4 周计划。
     *
     * @param templateId 可选。传了就用会员选中的模板（个性化的关键）；
     *                   不传则按档案目标自动匹配，兼容旧前端与脚本。
     */
    @PostMapping("/plans")
    public Result<PlanVO> generate(@RequestParam(required = false) Long templateId) {
        CurrentUser user = RequestContext.current();
        requireMember(user);
        return Result.ok(planService.generate(user.userId(), templateId));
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
     * 已发布模板列表（会员生成计划前从这里选）。
     */
    @GetMapping("/templates")
    public Result<List<TemplateVO>> templates() {
        return Result.ok(planService.listTemplates());
    }

    /**
     * 模板详情（含动作清单）。编辑模板必须先拿到当前内容。
     */
    @GetMapping("/templates/{templateId}")
    public Result<TemplateDetailVO> templateDetail(@PathVariable Long templateId) {
        CurrentUser user = RequestContext.current();
        if (user == null) {
            throw new BizException(ErrorCode.FORBIDDEN, "请先登录");
        }
        return Result.ok(planService.getTemplateDetail(user.userId(), user.role(), templateId));
    }

    /**
     * 我创建的模板（教练端"我的模板"列表，含草稿与被驳回的）。
     */
    @GetMapping("/templates/owned")
    public Result<List<TemplateVO>> ownedTemplates() {
        CurrentUser user = RequestContext.current();
        requireCoachOrAdmin(user);
        return Result.ok(planService.listMyTemplates(user.userId()));
    }

    /**
     * 新建模板草稿（教练 / 管理员）。
     */
    @PostMapping("/templates")
    public Result<TemplateVO> createTemplate(@Valid @RequestBody TemplateCreateRequest request) {
        CurrentUser user = RequestContext.current();
        requireCoachOrAdmin(user);
        return Result.ok(planService.createTemplate(user.userId(), request));
    }

    /**
     * 修改自己的草稿模板（教练 / 管理员）。
     */
    @PutMapping("/templates/{templateId}")
    public Result<TemplateVO> updateTemplate(@PathVariable Long templateId,
                                             @Valid @RequestBody TemplateUpdateRequest request) {
        CurrentUser user = RequestContext.current();
        requireCoachOrAdmin(user);
        return Result.ok(planService.updateTemplate(user.userId(), templateId, request));
    }

    /**
     * 删除自己的草稿模板（教练 / 管理员）。
     */
    @DeleteMapping("/templates/{templateId}")
    public Result<Void> deleteTemplate(@PathVariable Long templateId) {
        CurrentUser user = RequestContext.current();
        requireCoachOrAdmin(user);
        planService.deleteTemplate(user.userId(), templateId);
        return Result.ok(null);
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

    /** 模板的写接口只给教练与管理员。 */
    private void requireCoachOrAdmin(CurrentUser user) {
        if (user == null || (!"COACH".equals(user.role()) && !"ADMIN".equals(user.role()))) {
            throw new BizException(ErrorCode.FORBIDDEN, "只有教练或管理员可以维护训练模板");
        }
    }
}