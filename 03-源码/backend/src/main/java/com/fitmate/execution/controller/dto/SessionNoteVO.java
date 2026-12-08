package com.fitmate.execution.controller.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 训练笔记视图（FR-16）。
 */
public record SessionNoteVO(
        Long sessionId,
        String note,
        List<String> photoUrls,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    public static SessionNoteVO of(com.fitmate.execution.domain.SessionNote note) {
        return new SessionNoteVO(note.sessionId(), note.note(), note.photoUrls(),
                note.createdAt(), note.updatedAt());
    }
}