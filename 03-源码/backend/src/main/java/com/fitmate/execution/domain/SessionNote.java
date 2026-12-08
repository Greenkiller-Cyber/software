package com.fitmate.execution.domain;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 训练笔记与照片（FR-16）。
 *
 * <p>与会话是 1:1，但**生命周期不同**：会话结束后不可变，笔记可以随时补充、改写。
 * 所以它是一个独立的小聚合，而不是会话的字段。
 *
 * @param note      训练感受 / 动作问题，可空（只传照片也算有效记录）
 * @param photoUrls 照片相对 URL，最多 {@link #MAX_PHOTOS} 张
 */
public record SessionNote(
        Long id,
        Long sessionId,
        Long memberId,
        String note,
        List<String> photoUrls,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    /** 与 DDL 的 VARCHAR(500) 对齐：超长在应用层拦，不用等数据库报错。 */
    public static final int MAX_NOTE = 500;

    public static final int MAX_PHOTOS = 5;

    /** 单张照片 URL 上限，与 DDL 的 photo_urls 长度预算一致。 */
    public static final int MAX_URL = 255;

    public static SessionNote empty(Long sessionId, Long memberId) {
        return new SessionNote(null, sessionId, memberId, null, List.of(), null, null);
    }

    public boolean isEmpty() {
        return (note == null || note.isBlank()) && photoUrls.isEmpty();
    }
}