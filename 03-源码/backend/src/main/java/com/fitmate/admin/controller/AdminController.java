package com.fitmate.admin.controller;

import com.fitmate.admin.application.AuditService;
import com.fitmate.admin.application.dto.AdminOverviewVO;
import com.fitmate.admin.application.dto.AuditQueueItemVO;
import com.fitmate.admin.application.dto.AuditTaskVO;
import com.fitmate.admin.application.dto.CoachQualificationVO;
import com.fitmate.admin.application.dto.TemplateBriefVO;
import com.fitmate.admin.controller.dto.AuditDecisionRequest;
import com.fitmate.admin.controller.dto.CoachQualificationRequest;
import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import com.fitmate.common.Result;
import com.fitmate.common.security.CurrentUser;
import com.fitmate.common.security.RequestContext;
import com.fitmate.stats.application.WeeklyReportService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAdjusters;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 管理端接口：模板提交审核、待审队列、审核决定、运营看板。
 *
 * <p>接口路径与说明书 §3.5 的接口表一致（IF-05 `POST /api/v1/audits/{id}/decision`）。
 * 角色边界：队列与决定只有 ADMIN 能调；提交审核教练也能调（提交自己的模板）。
 */
@RestController
@RequestMapping("/api/v1")
public class AdminController {

    private final AuditService auditService;
    private final WeeklyReportService weeklyReportService;

    public AdminController(AuditService auditService, WeeklyReportService weeklyReportService) {
        this.auditService = auditService;
        this.weeklyReportService = weeklyReportService;
    }

    /**
     * 提交模板待审。教练提交自己的模板，管理员可代提交。
     */
    @PostMapping("/templates/{id}/submit")
    public Result<AuditTaskVO> submit(@PathVariable Long id) {
        CurrentUser user = RequestContext.current();
        requireRoles(user, "该操作仅限教练或管理员执行", "COACH", "ADMIN");
        return Result.ok(AuditTaskVO.from(
                auditService.submitTemplate(id, user.userId(), user.role())));
    }

    /**
     * 我的模板：教练看自己的，管理员看全部。前端据此决定「提交审核」能不能点。
     */
    @GetMapping("/templates/mine")
    public Result<List<TemplateBriefVO>> myTemplates() {
        CurrentUser user = RequestContext.current();
        requireRoles(user, "该操作仅限教练或管理员执行", "COACH", "ADMIN");
        return Result.ok(auditService.myTemplates(user.userId(), user.role()));
    }

    /**
     * 我的教练资质：教练端提交后刷新、被驳回时看理由。
     */
    @GetMapping("/coach/qualification")
    public Result<CoachQualificationVO> myQualification() {
        CurrentUser user = RequestContext.current();
        requireRoles(user, "该操作仅限教练执行", "COACH");
        return Result.ok(auditService.myQualification(user.userId(), true));
    }

    /**
     * 提交教练资质（FR-17）：教练本人提交，管理员可代提交。
     *
     * <p>与模板审核共用 `t_audit_task`，管理员在同一个待审队列里处理两类对象。
     */
    @PostMapping("/coach/qualification")
    public Result<CoachQualificationVO> submitQualification(
            @Valid @RequestBody CoachQualificationRequest request) {
        CurrentUser user = RequestContext.current();
        requireRoles(user, "该操作仅限教练或管理员执行", "COACH", "ADMIN");
        return Result.ok(auditService.submitCoachQualification(user.userId(), user.userId(), user.role(),
                request.certifications(), request.years(), request.intro()));
    }

    /**
     * 下架已上架的模板：管理员可下架任意模板，教练只能下架自己的。
     *
     * <p>下架不删数据，历史计划因为存了快照不受影响（§4.3）。
     */
    @PostMapping("/templates/{id}/offline")
    public Result<TemplateBriefVO> offline(@PathVariable Long id) {
        CurrentUser user = RequestContext.current();
        requireRoles(user, "该操作仅限教练或管理员执行", "COACH", "ADMIN");
        return Result.ok(auditService.offlineTemplate(id, user.userId(), user.role()));
    }

    /**
     * 待审队列（含模板摘要），仅管理员。
     */
    @GetMapping("/audits")
    public Result<List<AuditQueueItemVO>> queue() {
        requireAdmin(RequestContext.current());
        return Result.ok(auditService.queue());
    }

    /**
     * 审核决定：通过 = 模板上架，驳回 = 模板 REJECTED 且版本 +1。
     */
    @PostMapping("/audits/{id}/decision")
    public Result<AuditTaskVO> decision(@PathVariable Long id,
                                        @Valid @RequestBody AuditDecisionRequest request) {
        CurrentUser user = RequestContext.current();
        requireAdmin(user);
        return Result.ok(AuditTaskVO.from(
                auditService.decide(id, user.userId(), request.pass(), request.comment())));
    }

    /**
     * 手动触发周报批量生成（补 FR-30 只能等定时任务的缺口）。
     *
     * <p>为什么需要它：定时任务固定在周一 02:00，演示与排障时"等下周"不现实；
     * 学员端只有一个"看我的周报"，出问题没人能判断是数据没聚合还是生成失败。
     * 给管理员一个可重放的入口，才能把"生成"和"查看"两件事分开验证。
     *
     * <p>幂等：底层是 upsert，同一周重复调用只覆盖内容，不会产生重复行。
     */
    @PostMapping("/admin/reports/batch")
    public Result<Map<String, Object>> batchWeeklyReports(
            @RequestParam(required = false) String weekStart) {
        CurrentUser user = RequestContext.current();
        requireRoles(user, "该操作仅限管理员执行", "ADMIN");

        LocalDate target;
        if (weekStart == null || weekStart.isBlank()) {
            target = LocalDate.now()
                    .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    .minusWeeks(1);
        } else {
            try {
                target = LocalDate.parse(weekStart.trim());
            } catch (DateTimeParseException e) {
                throw new BizException(ErrorCode.PARAM_INVALID, "weekStart 需为 YYYY-MM-DD");
            }
        }
        LocalDate monday = target.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));

        int count = weeklyReportService.generateForAll(monday);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("weekStart", monday.toString());
        body.put("weekEnd", monday.plusDays(6).toString());
        body.put("count", count);
        return Result.ok(body);
    }

    /**
     * 运营看板（聚合、脱敏），仅管理员。
     */
    @GetMapping("/admin/overview")
    public Result<AdminOverviewVO> overview() {
        requireAdmin(RequestContext.current());
        return Result.ok(AdminOverviewVO.from(auditService.overview()));
    }

    private void requireAdmin(CurrentUser user) {
        requireRoles(user, "该操作仅限管理员执行", "ADMIN");
    }

    private void requireRoles(CurrentUser user, String deniedMessage, String... roles) {
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "请先登录");
        }
        for (String role : roles) {
            if (role.equals(user.role())) {
                return;
            }
        }
        throw new BizException(ErrorCode.FORBIDDEN, deniedMessage);
    }
}
