package com.fitmate.stats.infrastructure.persistence;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface EventConsumeLogMapper {

    /**
     * INSERT IGNORE + 唯一索引 = 原子的"首次消费"判定。
     *
     * @return 1 表示插入成功（首次消费）；0 表示已存在（重复事件）
     */
    @Insert("INSERT IGNORE INTO t_event_consume_log (event_id, consumer) VALUES (#{eventId}, #{consumer})")
    int insertIgnore(@Param("eventId") String eventId, @Param("consumer") String consumer);
}