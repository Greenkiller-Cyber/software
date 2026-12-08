package com.fitmate.coach.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 带训 / 答疑申请（FR-20）。
 *
 * @param preferredDate 期望日期；答疑可为空
 * @param reply         教练回复，完成时填写
 */
public record CoachRequest(
        Long id,
        Long memberId,
        Long coachId,
        RequestType type,
        String title,
        String content,
        LocalDate preferredDate,
        RequestStatus status,
        String reply,
        LocalDateTime decidedAt,
        LocalDateTime finishedAt,
        LocalDateTime createdAt
) {

    public static final int MAX_TITLE = 80;

    public static final int MAX_CONTENT = 500;

    public static final int MAX_REPLY = 500;

    /** 同时挂着的待处理申请上限：防止把教练的收件箱刷满。 */
    public static final int MAX_PENDING = 3;

    public CoachRequest accepted(LocalDateTime now) {
        return new CoachRequest(id, memberId, coachId, type, title, content, preferredDate,
                RequestStatus.ACCEPTED, reply, now, finishedAt, createdAt);
    }

    public CoachRequest completed(String reply, LocalDateTime now) {
        return new CoachRequest(id, memberId, coachId, type, title, content, preferredDate,
                RequestStatus.COMPLETED, reply, decidedAt, now, createdAt);
    }

    public CoachRequest cancelled(LocalDateTime now) {
        return new CoachRequest(id, memberId, coachId, type, title, content, preferredDate,
                RequestStatus.CANCELLED, reply, now, finishedAt, createdAt);
    }
}