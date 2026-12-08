package com.fitmate.coach.application.dto;

import com.fitmate.coach.domain.CoachRequest;
import com.fitmate.coach.domain.RequestStatus;
import com.fitmate.coach.domain.RequestType;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 申请视图（FR-20）。
 */
public record CoachRequestVO(
        Long id,
        Long memberId,
        Long coachId,
        String type,
        String typeLabel,
        String title,
        String content,
        LocalDate preferredDate,
        String status,
        String statusLabel,
        String reply,
        LocalDateTime decidedAt,
        LocalDateTime finishedAt,
        LocalDateTime createdAt
) {

    public static CoachRequestVO of(CoachRequest request) {
        return new CoachRequestVO(request.id(), request.memberId(), request.coachId(),
                request.type().name(), request.type().getLabel(), request.title(), request.content(),
                request.preferredDate(), request.status().name(), request.status().getLabel(),
                request.reply(), request.decidedAt(), request.finishedAt(), request.createdAt());
    }

    /** 便于测试断言状态。 */
    public boolean is(RequestStatus status) {
        return status.name().equals(this.status);
    }

    /** 便于测试断言类型。 */
    public boolean is(RequestType type) {
        return type.name().equals(this.type);
    }
}