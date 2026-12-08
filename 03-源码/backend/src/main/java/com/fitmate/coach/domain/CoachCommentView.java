package com.fitmate.coach.domain;

import java.time.LocalDateTime;

/**
 * 点评读模型（带双方昵称/姓名）。
 *
 * <p>为什么不复用 {@link CoachComment}：列表要显示"谁点评的、点评的是谁"，
 * 这两个字段来自 t_user / t_coach，属于展示需求；塞进领域对象会让它为了界面不断变胖。
 */
public record CoachCommentView(
        Long id,
        Long coachId,
        String coachName,
        Long memberId,
        String memberName,
        CommentTarget targetType,
        Long targetId,
        Integer rating,
        String content,
        LocalDateTime createdAt
) {
}