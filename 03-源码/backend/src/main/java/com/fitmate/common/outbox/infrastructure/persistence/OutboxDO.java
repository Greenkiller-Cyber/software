package com.fitmate.common.outbox.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 本地消息表持久化对象，对应 t_outbox。
 */
@Data
@TableName("t_outbox")
public class OutboxDO {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String eventType;

    private String payloadJson;

    private String status;

    private Integer retryCount;

    private LocalDateTime nextRetryAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}