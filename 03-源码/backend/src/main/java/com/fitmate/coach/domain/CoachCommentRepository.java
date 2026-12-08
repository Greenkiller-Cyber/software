package com.fitmate.coach.domain;

import java.util.List;

/**
 * 点评仓储端口。
 *
 * <p>没有 `update` / `delete`：点评是追加写的反馈记录（见 {@link CoachComment} 的说明）。
 */
public interface CoachCommentRepository {

    CoachComment save(CoachComment comment);

    /** 同一教练对同一对象是否已点评过（用于把 409 报得具体；唯一性最终由 DDL 保证）。 */
    boolean exists(Long coachId, CommentTarget targetType, Long targetId);

    /** 学员收到的点评，按时间倒序。 */
    List<CoachCommentView> listByMember(Long memberId, int limit);

    /** 教练对某个学员发过的点评，按时间倒序。 */
    List<CoachCommentView> listByCoachAndMember(Long coachId, Long memberId, int limit);
}