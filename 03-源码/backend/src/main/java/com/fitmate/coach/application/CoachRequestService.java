package com.fitmate.coach.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitmate.coach.application.dto.CoachRequestVO;
import com.fitmate.coach.domain.CoachRequest;
import com.fitmate.coach.domain.CoachRequestRepository;
import com.fitmate.coach.domain.RequestStatus;
import com.fitmate.coach.domain.RequestType;
import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import com.fitmate.common.outbox.OutboxMessage;
import com.fitmate.common.outbox.OutboxRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 带训 / 答疑申请（FR-20，无支付）。
 *
 * <p>这是唯一一条"学员发起、教练响应"的流程。四条规则值得单独说：
 * <ol>
 *   <li><b>必须先授权</b>：没授权就发申请，等于绕过学员的隐私开关直接找教练，一律 403；</li>
 *   <li><b>待处理最多 {@value CoachRequest#MAX_PENDING} 条</b>：否则一条求助被重复点击就能把教练收件箱刷满；</li>
 *   <li><b>只能改自己的</b>：教练只能处理发给自己的申请（403），学员只能撤自己的（403）——
 *       越权与不存在都返回 403/404，不泄露"这条申请存在但不是你的"；</li>
 *   <li><b>状态流转靠条件 UPDATE</b>：`WHERE status = 期望值`，受影响行数为 0 就是 409，
 *       两个人同时点"接单"只有一个成功。</li>
 * </ol>
 *
 * <p>通知走 Outbox 事件（ADR-007）：`coach` 不依赖 `notify`，事件类型 `notify.coach.request`，
 * 由 `notify` 侧的消费者落站内信。
 */
@Service
public class CoachRequestService {

    private static final int LIST_LIMIT = 50;

    private static final String EVENT_REQUEST = "notify.coach.request";

    private final CoachRequestRepository requestRepository;
    private final CoachAuthorizationLookup authorizationLookup;
    private final OutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;

    public CoachRequestService(CoachRequestRepository requestRepository,
                               CoachAuthorizationLookup authorizationLookup,
                               OutboxRepository outboxRepository,
                               ObjectMapper objectMapper) {
        this.requestRepository = requestRepository;
        this.authorizationLookup = authorizationLookup;
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public CoachRequestVO create(Long memberId, Long coachId, RequestType type, String title,
                                 String content, LocalDate preferredDate) {
        if (coachId == null || type == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "教练与申请类型不能为空");
        }
        String t = requireText(title, CoachRequest.MAX_TITLE, "标题");
        String c = requireText(content, CoachRequest.MAX_CONTENT, "说明");
        if (type == RequestType.TRAINING && preferredDate == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "带训预约需要选择期望日期");
        }
        if (preferredDate != null && preferredDate.isBefore(LocalDate.now())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "期望日期不能早于今天");
        }
        if (!authorizationLookup.hasAuthorization(memberId, coachId)) {
            throw new BizException(ErrorCode.FORBIDDEN, "请先授权该教练，再发起申请");
        }
        if (requestRepository.countPending(memberId) >= CoachRequest.MAX_PENDING) {
            throw new BizException(ErrorCode.CONFLICT,
                    "最多同时有 " + CoachRequest.MAX_PENDING + " 条待处理申请，请等教练回复或先撤回");
        }

        CoachRequest saved = requestRepository.insert(new CoachRequest(null, memberId, coachId, type,
                t, c, preferredDate, RequestStatus.PENDING, null, null, null, null));
        publish(coachId, saved, "收到一条新的" + type.getLabel() + "申请");
        return CoachRequestVO.of(saved);
    }

    /** 教练接单：PENDING → ACCEPTED。 */
    @Transactional
    public CoachRequestVO accept(Long coachId, Long requestId) {
        CoachRequest request = requireOwnedByCoach(coachId, requestId);
        if (request.status() != RequestStatus.PENDING) {
            throw new BizException(ErrorCode.CONFLICT,
                    "该申请当前状态是「" + request.status().getLabel() + "」，不能接单");
        }
        CoachRequest next = request.accepted(LocalDateTime.now());
        requireTransition(next, RequestStatus.PENDING);
        publish(request.memberId(), next, "教练已接单：" + next.title());
        return CoachRequestVO.of(next);
    }

    /** 教练完成：ACCEPTED → COMPLETED，必须给回复。 */
    @Transactional
    public CoachRequestVO complete(Long coachId, Long requestId, String reply) {
        CoachRequest request = requireOwnedByCoach(coachId, requestId);
        if (request.status() != RequestStatus.ACCEPTED) {
            throw new BizException(ErrorCode.CONFLICT,
                    "只有已接单的申请才能标记完成，当前是「" + request.status().getLabel() + "」");
        }
        String r = requireText(reply, CoachRequest.MAX_REPLY, "回复");
        CoachRequest next = request.completed(r, LocalDateTime.now());
        requireTransition(next, RequestStatus.ACCEPTED);
        publish(request.memberId(), next, "教练已完成你的申请：" + next.title());
        return CoachRequestVO.of(next);
    }

    /** 学员撤回：PENDING / ACCEPTED → CANCELLED。 */
    @Transactional
    public CoachRequestVO cancel(Long memberId, Long requestId) {
        CoachRequest request = requestRepository.findById(requestId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "申请不存在：" + requestId));
        if (!request.memberId().equals(memberId)) {
            throw new BizException(ErrorCode.FORBIDDEN, "只能撤回自己发起的申请");
        }
        if (request.status().terminal()) {
            throw new BizException(ErrorCode.CONFLICT,
                    "该申请已经是「" + request.status().getLabel() + "」，无需撤回");
        }
        CoachRequest next = request.cancelled(LocalDateTime.now());
        requireTransition(next, request.status());
        publish(request.coachId(), next, "学员撤回了申请：" + next.title());
        return CoachRequestVO.of(next);
    }

    @Transactional(readOnly = true)
    public List<CoachRequestVO> listMine(Long memberId) {
        return requestRepository.listByMember(memberId, LIST_LIMIT).stream()
                .map(CoachRequestVO::of).toList();
    }

    @Transactional(readOnly = true)
    public List<CoachRequestVO> listInbox(Long coachId) {
        return requestRepository.listByCoach(coachId, LIST_LIMIT).stream()
                .map(CoachRequestVO::of).toList();
    }

    private CoachRequest requireOwnedByCoach(Long coachId, Long requestId) {
        CoachRequest request = requestRepository.findById(requestId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "申请不存在：" + requestId));
        if (!request.coachId().equals(coachId)) {
            throw new BizException(ErrorCode.FORBIDDEN, "只能处理发给自己的申请");
        }
        return request;
    }

    private void requireTransition(CoachRequest next, RequestStatus expected) {
        int rows = requestRepository.updateStatus(next, expected);
        if (rows == 0) {
            throw new BizException(ErrorCode.CONFLICT, "状态已被其他操作改变，请刷新后重试");
        }
    }

    private String requireText(String value, int max, String field) {
        String text = value == null ? "" : value.trim();
        if (text.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, field + "不能为空");
        }
        if (text.length() > max) {
            throw new BizException(ErrorCode.PARAM_INVALID, field + "最多 " + max + " 字");
        }
        return text;
    }

    /** 事件写进 Outbox，由中继投递；通知失败不该让业务回滚。 */
    private void publish(Long userId, CoachRequest request, String message) {
        try {
            String payload = objectMapper.writeValueAsString(Map.of(
                    // 消费者按 (event_id, consumer) 去重，事件 ID 由生产者生成并随载荷带上
                    "eventId", java.util.UUID.randomUUID().toString(),
                    "userId", userId,
                    "type", "COACH_REQUEST",
                    "title", "带训 / 答疑申请",
                    "message", message,
                    "requestId", request.id(),
                    "status", request.status().name()));
            outboxRepository.save(OutboxMessage.newPending(EVENT_REQUEST, payload));
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL, "申请已保存，但通知派发失败");
        }
    }
}