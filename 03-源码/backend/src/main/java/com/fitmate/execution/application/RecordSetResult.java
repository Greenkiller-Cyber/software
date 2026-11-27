package com.fitmate.execution.application;

/**
 * 记录一组的返回。
 *
 * @param setRecordId 记录 ID
 * @param duplicated  是否为重复提交（true 表示本次未写入，返回的是首次结果）
 * @param tonnage     本组容量（重量 × 次数）
 */
public record RecordSetResult(Long setRecordId, boolean duplicated, java.math.BigDecimal tonnage) {
}