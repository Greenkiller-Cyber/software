package com.fitmate.common.outbox.infrastructure.persistence;

import com.fitmate.common.outbox.OutboxMessage;
import com.fitmate.common.outbox.OutboxRepository;
import com.fitmate.common.outbox.OutboxStatus;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Outbox 仓储实现。
 *
 * <p>重试策略：失败后 retry_count+1，next_retry_at 按 1s × 2^n 退避（上限 60s）；
 * 超过 5 次不再自动取用，留在表中等待人工重放（不会静默删除 —— 事件是事实，不能丢）。
 */
@Repository
public class OutboxRepositoryImpl implements OutboxRepository {

    private static final Logger log = LoggerFactory.getLogger(OutboxRepositoryImpl.class);
    private static final int MAX_RETRY = 5;
    private static final int MAX_BACKOFF_SEC = 60;

    private final OutboxMapper mapper;

    public OutboxRepositoryImpl(OutboxMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public void save(OutboxMessage message) {
        OutboxDO d = new OutboxDO();
        d.setEventType(message.eventType());
        d.setPayloadJson(message.payload());
        d.setStatus(OutboxStatus.NEW.name());
        d.setRetryCount(0);
        mapper.insert(d);
    }

    @Override
    public List<OutboxMessage> findPending(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 500));
        LocalDateTime now = LocalDateTime.now();
        List<OutboxDO> rows = mapper.selectList(Wrappers.<OutboxDO>lambdaQuery()
                .in(OutboxDO::getStatus, OutboxStatus.NEW.name(), OutboxStatus.FAILED.name())
                .lt(OutboxDO::getRetryCount, MAX_RETRY)
                .and(w -> w.isNull(OutboxDO::getNextRetryAt).or().le(OutboxDO::getNextRetryAt, now))
                .orderByAsc(OutboxDO::getId)
                .last("LIMIT " + safeLimit));
        return rows.stream().map(this::toDomain).toList();
    }

    @Override
    public void markSent(Long id) {
        OutboxDO d = new OutboxDO();
        d.setId(id);
        d.setStatus(OutboxStatus.SENT.name());
        mapper.updateById(d);
    }

    @Override
    public void markFailed(Long id, String reason) {
        OutboxDO current = mapper.selectById(id);
        if (current == null) {
            return;
        }
        int retry = (current.getRetryCount() == null ? 0 : current.getRetryCount()) + 1;
        long backoffSec = Math.min(MAX_BACKOFF_SEC, 1L << Math.min(retry, 6));

        OutboxDO d = new OutboxDO();
        d.setId(id);
        d.setStatus(retry >= MAX_RETRY ? OutboxStatus.FAILED.name() : OutboxStatus.NEW.name());
        d.setRetryCount(retry);
        d.setNextRetryAt(LocalDateTime.now().plusSeconds(backoffSec));
        mapper.updateById(d);

        log.warn("outbox 投递失败 id={} retry={} 下次重试={}s 原因={}", id, retry, backoffSec, reason);
    }

    private OutboxMessage toDomain(OutboxDO d) {
        return new OutboxMessage(d.getId(), d.getEventType(), d.getPayloadJson(),
                OutboxStatus.valueOf(d.getStatus()),
                d.getRetryCount() == null ? 0 : d.getRetryCount(),
                d.getNextRetryAt());
    }
}