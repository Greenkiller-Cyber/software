package com.fitmate.execution.application;

import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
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

    public SessionService(SessionRepository sessionRepository) {
        this.sessionRepository = sessionRepository;
    }

    @Transactional
    public WorkoutSession start(Long memberId, Long planDayId) {
        return sessionRepository.save(WorkoutSession.start(memberId, planDayId));
    }

    /**
     * 结束会话。重复调用幂等（已结束则原样返回），避免前端重试报错。
     */
    @Transactional
    public WorkoutSession finish(Long memberId, Long sessionId) {
        WorkoutSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "会话不存在：" + sessionId));
        if (!session.memberId().equals(memberId)) {
            throw new BizException(ErrorCode.FORBIDDEN, "不能操作他人会话");
        }
        return sessionRepository.save(session.finish());
    }
}