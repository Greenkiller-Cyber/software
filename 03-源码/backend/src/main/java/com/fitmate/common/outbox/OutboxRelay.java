package com.fitmate.common.outbox;

import com.fitmate.common.event.EventDispatcher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Outbox 中继器：定时把待投递事件交给 {@link EventDispatcher}。
 *
 * <p>单实例下用进程内定时任务即可；多实例时需要分布式锁（见 §6.7），
 * 但即使同时执行也不会重复消费 —— 消费端有幂等表兜底。
 */
@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);
    private static final int BATCH_SIZE = 100;

    private final OutboxRepository outboxRepository;
    private final EventDispatcher eventDispatcher;

    public OutboxRelay(OutboxRepository outboxRepository, EventDispatcher eventDispatcher) {
        this.outboxRepository = outboxRepository;
        this.eventDispatcher = eventDispatcher;
    }

    @Scheduled(fixedDelayString = "${fitmate.outbox.poll-ms:2000}",
               initialDelayString = "${fitmate.outbox.initial-delay-ms:5000}")
    public void relay() {
        List<OutboxMessage> pending;
        try {
            pending = outboxRepository.findPending(BATCH_SIZE);
        } catch (Exception e) {
            // 数据库不可用时不刷屏：降为 debug，避免每秒一条 ERROR
            log.debug("outbox 扫描失败（数据库不可用？）：{}", e.getMessage());
            return;
        }
        if (pending.isEmpty()) {
            return;
        }
        int ok = 0;
        for (OutboxMessage message : pending) {
            try {
                eventDispatcher.dispatch(message);
                outboxRepository.markSent(message.id());
                ok++;
            } catch (Exception e) {
                outboxRepository.markFailed(message.id(), e.getMessage());
            }
        }
        log.info("outbox 中继：待投递 {} 条，成功 {} 条", pending.size(), ok);
    }
}