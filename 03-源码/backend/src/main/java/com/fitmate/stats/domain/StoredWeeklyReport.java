package com.fitmate.stats.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 已落库的周报快照（payload 保持 JSON 原文）。
 *
 * <p>不在仓储层反序列化：JSON 结构属于应用层的事，基础设施只负责"原样存取"，
 * 这样 payload 结构演进时不用改 SQL 层。
 *
 * @param weekStart   周一日期
 * @param payloadJson 快照 JSON
 * @param generatedAt 生成时间
 */
public record StoredWeeklyReport(LocalDate weekStart, String payloadJson, LocalDateTime generatedAt) {
}