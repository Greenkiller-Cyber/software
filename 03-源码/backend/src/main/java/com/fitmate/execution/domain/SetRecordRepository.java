package com.fitmate.execution.domain;

import java.util.Optional;

/**
 * 组次记录仓储端口。
 */
public interface SetRecordRepository {

    /**
     * 保存组次。若 clientToken 已存在（并发重试），实现方应返回已存在的记录而非抛错。
     */
    SetRecord save(SetRecord record);

    Optional<SetRecord> findByClientToken(String clientToken);
}