package com.fitmate.execution.controller;

import com.fitmate.common.Result;
import com.fitmate.execution.application.RecordSetCommand;
import com.fitmate.execution.application.RecordSetResult;
import com.fitmate.execution.application.RecordSetService;
import com.fitmate.execution.application.SessionService;
import com.fitmate.execution.controller.dto.SessionVO;
import com.fitmate.execution.controller.dto.SetRecordRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 训练执行接口：开始会话 → 记录组次 → 结束会话。
 *
 * <p><b>临时身份来源</b>：当前从请求头 {@code X-User-Id} 取用户（JWT 在第 9 周接入，见 ADR-005）。
 * 这不是最终方案，注释在此以免被误认为安全设计。
 */
@RestController
@RequestMapping("/api/v1/sessions")
public class SessionController {

    private final SessionService sessionService;
    private final RecordSetService recordSetService;

    public SessionController(SessionService sessionService, RecordSetService recordSetService) {
        this.sessionService = sessionService;
        this.recordSetService = recordSetService;
    }

    /**
     * 开始一次训练。planDayId 为空表示自由训练。
     */
    @PostMapping
    public Result<SessionVO> start(@RequestHeader("X-User-Id") Long userId,
                                   @RequestParam(required = false) Long planDayId) {
        return Result.ok(SessionVO.of(sessionService.start(userId, planDayId)));
    }

    /**
     * 记录一组。重复提交（同一 clientToken）返回首次结果，{@code duplicated=true}。
     */
    @PostMapping("/{sessionId}/sets")
    public Result<RecordSetResult> record(@RequestHeader("X-User-Id") Long userId,
                                          @PathVariable Long sessionId,
                                          @Valid @RequestBody SetRecordRequest request) {
        RecordSetCommand command = new RecordSetCommand(
                userId, sessionId, request.exerciseId(), request.setIndex(),
                request.weightKg(), request.reps(), request.rpe(), request.clientToken());
        return Result.ok(recordSetService.record(command));
    }

    /**
     * 结束会话。重复调用幂等。
     */
    @PostMapping("/{sessionId}/finish")
    public Result<SessionVO> finish(@RequestHeader("X-User-Id") Long userId,
                                    @PathVariable Long sessionId) {
        return Result.ok(SessionVO.of(sessionService.finish(userId, sessionId)));
    }
}