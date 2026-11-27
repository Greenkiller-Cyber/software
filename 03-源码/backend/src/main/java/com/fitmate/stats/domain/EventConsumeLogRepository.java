package com.fitmate.stats.domain;

/**
 * 消费幂等表端口。用唯一约束实现"至多一次"，而不是"先查后写"（有竞态）。
 */
public interface EventConsumeLogRepository {

    /**
     * @return true 表示本次是首次消费（可以继续处理）；false 表示重复事件（应跳过）
     */
    boolean markConsumed(String eventId, String consumer);
}