package com.fitmate.common.event;

import com.fitmate.common.outbox.OutboxMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 本地分发器（默认）：进程内直接路由，无需 MQ。
 *
 * <p>这是 ADR-007 中"MQ 不可用时的降级形态"的实现：语义与 MQ 模式一致
 * （同样经过 Outbox、同样靠幂等表去重），区别只是没有网络与持久队列。
 * 单机演示环境用它，可少一个故障点。
 */
@Component
@ConditionalOnProperty(name = "fitmate.mq.enabled", havingValue = "false", matchIfMissing = true)
public class LocalEventDispatcher implements EventDispatcher {

    private static final Logger log = LoggerFactory.getLogger(LocalEventDispatcher.class);

    private final EventRouter eventRouter;

    public LocalEventDispatcher(EventRouter eventRouter) {
        this.eventRouter = eventRouter;
    }

    @Override
    public void dispatch(OutboxMessage message) {
        log.debug("本地投递 outboxId={} type={}", message.id(), message.eventType());
        eventRouter.route(message.eventType(), message.payload());
    }
}