package com.fitmate.execution.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import com.fitmate.common.outbox.OutboxMessage;
import com.fitmate.common.outbox.OutboxRepository;
import com.fitmate.execution.domain.SessionFinishedEvent;
import com.fitmate.execution.domain.SessionRepository;
import com.fitmate.execution.domain.WorkoutSession;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 训练会话的开启与结束。
 */
@Service
public class SessionService {

    private final SessionRepository sessionRepository;
    private final OutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;

    public SessionService(SessionRepository sessionRepository, OutboxRepository outboxRepository,
                          ObjectMapper objectMapper) {
        this.sessionRepository = sessionRepository;
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public WorkoutSession start(Long memberId, Long planDayId) {
        return sessionRepository.save(WorkoutSession.start(memberId, planDayId));
    }

    /**
     * 结束会话。重复调用幂等（已结束则原样返回），避免前端重试报错。
     *
     * <p>结束事件与状态变更为同一事务：先落库、再写 Outbox，中继器负责投递，
     * 这样"会话已结束但通知没发"不会因为进程崩溃而永久丢失。
     * 重复结束产生的 eventId 相同，消费端靠 `consume_log` 去重，不会生成两条通知。
     */
    @Transactional
    public WorkoutSession finish(Long memberId, Long sessionId) {
        WorkoutSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "会话不存在：" + sessionId));
        if (!session.memberId().equals(memberId)) {
            throw new BizException(ErrorCode.FORBIDDEN, "不能操作他人会话");
        }

        WorkoutSession finished = sessionRepository.save(session.finish());

        SessionFinishedEvent event = SessionFinishedEvent.of(finished);
        outboxRepository.save(OutboxMessage.newPending(event.type(), writeJson(event)));
        return finished;
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new BizException(ErrorCode.INTERNAL, "事件序列化失败");
        }
    }
}