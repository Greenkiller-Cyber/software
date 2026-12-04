package com.fitmate.admin.infrastructure.persistence;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 模板审核视图的查询结果（只读投影，不对应单一表）。
 */
@Data
public class TemplateBriefView {

    private Long id;

    private Long ownerId;

    private String status;

    private Integer version;

    private String name;

    private String goal;

    private Integer daysPerWeek;
}