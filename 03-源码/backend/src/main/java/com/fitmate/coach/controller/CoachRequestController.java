package com.fitmate.coach.controller;

import com.fitmate.coach.application.CoachRequestService;
import com.fitmate.coach.application.dto.CoachRequestVO;
import com.fitmate.coach.controller.dto.CoachRequestCreateRequest;
import com.fitmate.coach.controller.dto.CoachRequestReplyRequest;
import com.fitmate.common.Result;
import com.fitmate.common.security.RequestContext;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 带训 / 答疑申请（FR-20）。
 *
 * <p>学员视角：发起、撤回、看自己的申请；教练视角：收件箱、接单、完成。
 * 两条视角共用同一组路径，靠角色与归属校验区分 —— 不按角色拆两套 URL，
 * 因为同一张申请在两边看到的是同一条记录。
 */
@RestController
@RequestMapping("/api/v1/coach/requests")
public class CoachRequestController {

    private final CoachRequestService service;

    public CoachRequestController(CoachRequestService service) {
        this.service = service;
    }

    /** 学员发起申请（必须先授权该教练）。 */
    @PostMapping
    public Result<CoachRequestVO> create(@Valid @RequestBody CoachRequestCreateRequest request) {
        return Result.ok(service.create(RequestContext.currentUserId(), request.coachId(),
                request.type(), request.title(), request.content(), request.preferredDate()));
    }

    /** 学员查看自己发起的申请。 */
    @GetMapping("/mine")
    public Result<List<CoachRequestVO>> mine() {
        return Result.ok(service.listMine(RequestContext.currentUserId()));
    }

    /** 教练查看发给自己的申请。 */
    @GetMapping("/inbox")
    public Result<List<CoachRequestVO>> inbox() {
        return Result.ok(service.listInbox(RequestContext.currentUserId()));
    }

    /** 教练接单：PENDING → ACCEPTED。 */
    @PostMapping("/{requestId}/accept")
    public Result<CoachRequestVO> accept(@PathVariable Long requestId) {
        return Result.ok(service.accept(RequestContext.currentUserId(), requestId));
    }

    /** 教练完成：ACCEPTED → COMPLETED，必须写回复。 */
    @PostMapping("/{requestId}/complete")
    public Result<CoachRequestVO> complete(@PathVariable Long requestId,
                                           @Valid @RequestBody CoachRequestReplyRequest request) {
        return Result.ok(service.complete(RequestContext.currentUserId(), requestId, request.reply()));
    }

    /** 学员撤回：PENDING / ACCEPTED → CANCELLED。 */
    @PostMapping("/{requestId}/cancel")
    public Result<CoachRequestVO> cancel(@PathVariable Long requestId) {
        return Result.ok(service.cancel(RequestContext.currentUserId(), requestId));
    }
}