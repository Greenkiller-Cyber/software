package com.fitmate.common.outbox;

import com.fitmate.common.event.EventDispatcher;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 中继器行为：成功标记 SENT，失败标记 FAILED 且不中断后续消息。
 */
class OutboxRelayTest {

    @Test
    @DisplayName("投递成功的标记 SENT")
    void marksSentOnSuccess() {
        FakeOutboxRepository repo = new FakeOutboxRepository(List.of(
                OutboxMessage.newPending("stat.daily.aggregate", "{}")));
        OutboxRelay relay = new OutboxRelay(repo, message -> { });

        relay.relay();

        assertThat(repo.sent).hasSize(1);
        assertThat(repo.failed).isEmpty();
    }

    @Test
    @DisplayName("一条失败不影响其余消息，并记录失败")
    void continuesAfterFailure() {
        FakeOutboxRepository repo = new FakeOutboxRepository(List.of(
                new OutboxMessage(1L, "stat.daily.aggregate", "{}", OutboxStatus.NEW, 0, null),
                new OutboxMessage(2L, "stat.daily.aggregate", "{}", OutboxStatus.NEW, 0, null)));
        EventDispatcher dispatcher = message -> {
            if (message.id() == 1L) {
                throw new IllegalStateException("模拟 MQ 不可用");
            }
        };
        OutboxRelay relay = new OutboxRelay(repo, dispatcher);

        relay.relay();

        assertThat(repo.failed).containsExactly(1L);
        assertThat(repo.sent).containsExactly(2L);
    }

    static class FakeOutboxRepository implements OutboxRepository {
        private final List<OutboxMessage> pending;
        final List<Long> sent = new ArrayList<>();
        final List<Long> failed = new ArrayList<>();

        FakeOutboxRepository(List<OutboxMessage> pending) {
            this.pending = pending;
        }

        @Override
        public void save(OutboxMessage message) {
        }

        @Override
        public List<OutboxMessage> findPending(int limit) {
            return pending;
        }

        @Override
        public void markSent(Long id) {
            sent.add(id);
        }

        @Override
        public void markFailed(Long id, String reason) {
            failed.add(id);
        }
    }
}