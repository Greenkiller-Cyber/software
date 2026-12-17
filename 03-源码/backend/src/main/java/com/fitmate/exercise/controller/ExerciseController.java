package com.fitmate.exercise.controller;

import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import com.fitmate.common.Result;
import com.fitmate.common.security.CurrentUser;
import com.fitmate.common.security.RequestContext;
import com.fitmate.exercise.application.ExerciseAdminService;
import com.fitmate.exercise.application.ExerciseQueryService;
import com.fitmate.exercise.application.dto.ExerciseVO;
import com.fitmate.exercise.controller.dto.ExerciseSaveRequest;
import com.fitmate.exercise.domain.Equipment;
import com.fitmate.exercise.domain.MuscleGroup;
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
 * 动作库接口。
 *
 * <p>读：所有登录用户（会员看动作要领、教练排模板）。
 * 写：只有管理员 —— 动作库是全局字典，教练各自增删会让同一动作出现三个名字。
 *
 * <p>控制器只做参数接收、身份校验与响应包装，不含业务逻辑（规则 R-01）。
 */
@RestController
@RequestMapping("/api/v1/exercises")
public class ExerciseController {

    private final ExerciseQueryService exerciseQueryService;
    private final ExerciseAdminService exerciseAdminService;

    public ExerciseController(ExerciseQueryService exerciseQueryService,
                              ExerciseAdminService exerciseAdminService) {
        this.exerciseQueryService = exerciseQueryService;
        this.exerciseAdminService = exerciseAdminService;
    }

    /**
     * 动作列表，可按肌群与器械过滤。
     *
     * @param muscleGroup 可选，取值如 CHEST / BACK
     * @param equipment   可选，取值如 BARBELL / BODYWEIGHT
     */
    @GetMapping
    public Result<List<ExerciseVO>> list(
            @RequestParam(required = false) MuscleGroup muscleGroup,
            @RequestParam(required = false) Equipment equipment,
            @RequestParam(defaultValue = "false") boolean includeDisabled) {
        return Result.ok(exerciseQueryService.list(muscleGroup, equipment, includeDisabled));
    }

    @GetMapping("/{id}")
    public Result<ExerciseVO> detail(@PathVariable Long id) {
        return Result.ok(exerciseQueryService.getById(id));
    }

    /**
     * 新增动作（管理员）。
     */
    @PostMapping
    public Result<ExerciseVO> create(@Valid @RequestBody ExerciseSaveRequest request) {
        requireAdmin();
        return Result.ok(exerciseAdminService.create(request));
    }

    /**
     * 修改动作（管理员）。停用状态不在这里改。
     */
    @PutMapping("/{id}")
    public Result<ExerciseVO> update(@PathVariable Long id,
                                     @Valid @RequestBody ExerciseSaveRequest request) {
        requireAdmin();
        return Result.ok(exerciseAdminService.update(id, request));
    }

    /**
     * 停用动作（管理员）。停用而非删除：历史计划里的动作名还能查到。
     */
    @DeleteMapping("/{id}")
    public Result<Void> disable(@PathVariable Long id) {
        requireAdmin();
        exerciseAdminService.disable(id);
        return Result.ok(null);
    }

    /**
     * 重新启用动作（管理员）。
     */
    @PostMapping("/{id}/enable")
    public Result<Void> enable(@PathVariable Long id) {
        requireAdmin();
        exerciseAdminService.enable(id);
        return Result.ok(null);
    }

    private void requireAdmin() {
        CurrentUser user = RequestContext.current();
        if (user == null || !"ADMIN".equals(user.role())) {
            throw new BizException(ErrorCode.FORBIDDEN, "只有管理员可以维护动作库");
        }
    }
}