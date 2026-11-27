package com.fitmate.common.outbox;

/**
 * Outbox 状态。FAILED 不丢弃，由定时任务按退避策略重试，超过上限后转人工处理。
 */
public enum OutboxStatus {
    NEW,
    SENT,
    FAILED
}