package com.fitmate.coach.domain;

import java.time.LocalDateTime;

/**
 * 教练点评。
 *
 * <p>不可变的反馈记录：没有 `deleted`、没有修改接口。要更正就再发一条 ——
 * 学员收到过的东西不能凭空消失，否则"教练说过什么"就没有可信记录了。
 *
 * @param targetType 对象类型（训练 / 计划）
 * @param targetId   对象 ID；归属由 {@link CommentTargetGateway} 校验，本对象不关心
 * @param rating     1–5 主观评分，可空（"只想说两句"时不必打分）
 */
public record CoachComment(
        Long id,
        Long coachId,
        Long memberId,
        CommentTarget targetType,
        Long targetId,
        Integer rating,
        String content,
        LocalDateTime createdAt
) {

    /** 正文长度下限：少于 10 个字基本等于"加油"，对学员没有信息量。 */
    public static final int MIN_CONTENT = 10;

    /** 上限与 DDL 的 VARCHAR(500) 对齐。 */
    public static final int MAX_CONTENT = 500;

    public static final int MIN_RATING = 1;
    public static final int MAX_RATING = 5;

    public CoachComment {
        if (content != null) {
            content = content.trim();
        }
    }

    /** 正文摘要，用于站内信与列表折叠（超长按字符截断，不按字节，避免切坏中文）。 */
    public String excerpt(int maxChars) {
        if (content == null) {
            return "";
        }
        return content.length() <= maxChars ? content : content.substring(0, maxChars) + "…";
    }
}