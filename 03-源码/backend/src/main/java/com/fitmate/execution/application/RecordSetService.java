package com.fitmate.execution.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import com.fitmate.common.outbox.OutboxMessage;
import com.fitmate.common.outbox.OutboxRepository;
import com.fitmate.execution.domain.SetRecord;
import com.fitmate.execution.domain.SetRecordRepository;
import com.fitmate.execution.domain.SetRecordedEvent;
import com.fitmate.execution.domain.SessionRepository;
import com.fitmate.execution.domain.WorkoutSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Optional;

/**
 * 记录一组训练。
 *
 * <p>这是全系统最高频的写路径，设计要点：
 * <ol>
 *   <li><b>只做单表插入</b>，统计聚合不在这里算（异步，见 §6.5）；</li>
 *   <li><b>幂等</b>：clientToken 唯一约束 + 冲突后查回首次结果；</li>
 *   <li><b>不丢事件</b>：事件与业务写在同一本地事务里落到 t_outbox。</li>
 * </ol>
 */
@Service
public class RecordSetService {

    private static final Logger log = LoggerFactory.getLogger(RecordSetService.class);

    private final SessionRepository sessionRepository;
    private final SetRecordRepository setRecordRepository;
    private final OutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;

    public RecordSetService(SessionRepository sessionRepository,
                            SetRecordRepository setRecordRepository,
                            OutboxRepository outboxRepository,
                            ObjectMapper objectMapper) {
        this.sessionRepository = sessionRepository;
        this.setRecordRepository = setRecordRepository;
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public RecordSetResult record(RecordSetCommand cmd) {
        WorkoutSession session = sessionRepository.findById(cmd.sessionId())
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "会话不存在：" + cmd.sessionId()));

        if (!session.memberId().equals(cmd.memberId())) {
            // 不区分"会话不存在"与"不是你的"，避免通过错误差异探测他人会话
            throw new BizException(ErrorCode.FORBIDDEN, "不能向他人会话写入记录");
        }
        session.assertRecordable();

        // 1. 幂等前置检查（快路径，命中即返回）
        Optional<SetRecord> existing = setRecordRepository.findByClientToken(cmd.clientToken());
        if (existing.isPresent()) {
            log.debug("重复提交，返回首次结果 clientToken={}", cmd.clientToken());
            return toResult(existing.get(), true);
        }

        // 2. 领域对象构造即校验（非法数值在这里被拒绝）
        SetRecord record = new SetRecord(null, cmd.sessionId(), cmd.exerciseId(), cmd.setIndex(),
                cmd.weightKg(), cmd.reps(), cmd.rpe(), cmd.clientToken());

        SetRecord saved;
        try {
            saved = setRecordRepository.save(record);
        } catch (DuplicateKeyException e) {
            // 并发同 token 的竞态：唯一约束兜底，查回已存在的记录
            saved = setRecordRepository.findByClientToken(cmd.clientToken())
                    .orElseThrow(() -> new BizException(ErrorCode.CONFLICT, "记录冲突，请重试"));
            return toResult(saved, true);
        }

        // 3. 事件与业务同事务落 Outbox（消息最终一致，不阻塞写路径）
        SetRecordedEvent event = SetRecordedEvent.of(saved, session, LocalDate.now());
        outboxRepository.save(OutboxMessage.newPending(event.type(), writeJson(event)));
        log.debug("组次已记录 id={} eventId={}", saved.id(), event.eventId());

        return toResult(saved, false);
    }

    private RecordSetResult toResult(SetRecord record, boolean duplicated) {
        return new RecordSetResult(record.id(), duplicated, record.tonnage());
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            // 序列化失败属于编程错误，不是用户输入问题
            throw new BizException(ErrorCode.INTERNAL, "事件序列化失败");
        }
    }
}