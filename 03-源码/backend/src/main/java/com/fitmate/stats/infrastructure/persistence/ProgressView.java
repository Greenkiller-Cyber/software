package com.fitmate.stats.infrastructure.persistence;

import lombok.Data;

/**
 * 计划完成情况查询结果。
 */
@Data
public class ProgressView {

    private Integer planned;

    private Integer done;
}