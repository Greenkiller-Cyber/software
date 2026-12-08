package com.fitmate.execution.controller;

import com.fitmate.common.Result;
import com.fitmate.common.security.RequestContext;
import com.fitmate.execution.application.RecordSetCommand;
import com.fitmate.execution.application.RecordSetResult;
import com.fitmate.execution.application.RecordSetService;
import com.fitmate.execution.application.SessionNoteService;
import com.fitmate.execution.application.SessionService;
import com.fitmate.execution.controller.dto.SessionNoteRequest;
import com.fitmate.execution.controller.dto.SessionNoteVO;
import com.fitmate.execution.controller.dto.SessionVO;
import com.fitmate.execution.controller.dto.SetRecordRequest;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import org.springframework.web.bind.annotation.RestController;

/**
 * 训练执行接口：开始会话 → 记录组次 → 结束会话。
 *
 * <p>身份来自 {@link RequestContext}（由 {@code AuthInterceptor} 解析 JWT 后写入），
 * 控制器不再接收客户端自称的用户 ID。
 */
@RestController
@RequestMapping("/api/v1/sessions")
public class SessionController {

    private final SessionService sessionService;
    private final RecordSetService recordSetService;
    private final SessionNoteService sessionNoteService;

    public SessionController(SessionService sessionService, RecordSetService recordSetService,
                             SessionNoteService sessionNoteService) {
        this.sessionService = sessionService;
        this.recordSetService = recordSetService;
        this.sessionNoteService = sessionNoteService;
    }

    /**
     * 开始一次训练。planDayId 为空表示自由训练。
     */
    @PostMapping
    public Result<SessionVO> start(@RequestParam(required = false) Long planDayId) {
        return Result.ok(SessionVO.of(sessionService.start(RequestContext.currentUserId(), planDayId)));
    }

    /**
     * 记录一组。重复提交（同一 clientToken）返回首次结果，{@code duplicated=true}。
     */
    @PostMapping("/{sessionId}/sets")
    public Result<RecordSetResult> record(@PathVariable Long sessionId,
                                          @Valid @RequestBody SetRecordRequest request) {
        RecordSetCommand command = new RecordSetCommand(
                RequestContext.currentUserId(), sessionId, request.exerciseId(), request.setIndex(),
                request.weightKg(), request.reps(), request.rpe(), request.clientToken());
        return Result.ok(recordSetService.record(command));
    }

    /**
     * 结束会话。重复调用幂等。
     */
    @PostMapping("/{sessionId}/finish")
    public Result<SessionVO> finish(@PathVariable Long sessionId) {
        return Result.ok(SessionVO.of(sessionService.finish(RequestContext.currentUserId(), sessionId)));
    }

    /**
     * 读取训练笔记（FR-16）。没有笔记时返回空对象而不是 404 ——
     * "还没写"是正常状态，前端不该为此走异常分支。
     */
    @GetMapping("/{sessionId}/note")
    public Result<SessionNoteVO> note(@PathVariable Long sessionId) {
        return Result.ok(SessionNoteVO.of(
                sessionNoteService.get(RequestContext.currentUserId(), sessionId)));
    }

    /**
     * 覆盖写入训练笔记与照片清单（FR-16）。
     */
    @PutMapping("/{sessionId}/note")
    public Result<SessionNoteVO> saveNote(@PathVariable Long sessionId,
                                          @Valid @RequestBody SessionNoteRequest request) {
        return Result.ok(SessionNoteVO.of(sessionNoteService.save(
                RequestContext.currentUserId(), sessionId, request.note(), request.photoUrls())));
    }

    /**
     * 上传一张训练照片（FR-16），返回追加后的笔记。
     *
     * <p>限制：JPG / PNG / WebP，单张 ≤ 5MB，每个会话最多 5 张。
     */
    @PostMapping(value = "/{sessionId}/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<SessionNoteVO> uploadPhoto(@PathVariable Long sessionId,
                                             @RequestPart("file") MultipartFile file) throws IOException {
        return Result.ok(SessionNoteVO.of(sessionNoteService.uploadPhoto(
                RequestContext.currentUserId(), sessionId, file.getOriginalFilename(),
                file.getContentType(), file.getBytes())));
    }
}