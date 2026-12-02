package com.fitmate.notify.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 通知持久化对象，对应 t_notification。
 */
@Data
@TableName("t_notification")
public class NotificationDO {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String type;

    private String payloadJson;

    private LocalDateTime readAt;

    private String status;

    private LocalDateTime createdAt;
}