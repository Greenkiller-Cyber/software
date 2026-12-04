package com.fitmate.admin.controller.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 审核决定请求。
 *
 * @param pass    true = 通过；false = 驳回
 * @param comment 审核意见；驳回时必填（服务层校验，这里只限长度）
 */
public record AuditDecisionRequest(@NotNull(message = "pass 不能为空") Boolean pass,
                                   @Size(max = 500, message = "审核意见不能超过 500 字") String comment) {
}