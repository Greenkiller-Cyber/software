package com.fitmate.common.outbox;

import java.util.List;

/**
 * Outbox 仓储端口（domain/common 层定义，infrastructure 层实现）。
 */
public interface OutboxRepository {

    /**
     * 与业务写在同一事务内落库。
     */
    void save(OutboxMessage message);

    /**
     * 取出待投递的一批消息（NEW，以及到期的 FAILED 重试）。
     */
    List<OutboxMessage> findPending(int limit);

    void markSent(Long id);

    /**
     * 标记失败并累计重试次数；达到上限后不再自动重试。
     */
    void markFailed(Long id, String reason);
}