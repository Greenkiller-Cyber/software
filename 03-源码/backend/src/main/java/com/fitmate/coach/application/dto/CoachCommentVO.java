package com.fitmate.coach.application.dto;

import com.fitmate.coach.domain.CoachComment;
import com.fitmate.coach.domain.CoachCommentView;

import java.time.LocalDateTime;

/**
 * 点评返回体。字段名与前端 `CoachCommentVO` 对齐。
 *
 * @param targetLabel 对象类型的中文名（"训练" / "计划"），前端不必再维护一份枚举映射
 */
public record CoachCommentVO(
        Long id,
        Long coachId,
        String coachName,
        Long memberId,
        String memberName,
        String targetType,
        String targetLabel,
        Long targetId,
        Integer rating,
        String content,
        LocalDateTime createdAt
) {

    /** 教练写完点评后返回自己这条（不需要双方昵称）。 */
    public static CoachCommentVO of(CoachComment comment) {
        return new CoachCommentVO(comment.id(), comment.coachId(), null, comment.memberId(), null,
                comment.targetType().name(), comment.targetType().label(), comment.targetId(),
                comment.rating(), comment.content(), comment.createdAt());
    }

    public static CoachCommentVO of(CoachCommentView view) {
        return new CoachCommentVO(view.id(), view.coachId(), view.coachName(), view.memberId(),
                view.memberName(), view.targetType().name(), view.targetType().label(),
                view.targetId(), view.rating(), view.content(), view.createdAt());
    }
}