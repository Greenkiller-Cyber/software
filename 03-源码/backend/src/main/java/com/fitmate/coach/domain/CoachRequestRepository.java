package com.fitmate.coach.domain;

import java.util.List;
import java.util.Optional;

/**
 * 带训 / 答疑申请仓储端口（FR-20）。
 */
public interface CoachRequestRepository {

    CoachRequest insert(CoachRequest request);

    Optional<CoachRequest> findById(Long id);

    /**
     * 带条件流转：只有当前状态等于 {@code expected} 时才更新。
     *
     * @return 受影响行数；0 表示状态已经被别人改过（并发或重复点击）
     */
    int updateStatus(CoachRequest request, RequestStatus expected);

    List<CoachRequest> listByMember(Long memberId, int limit);

    List<CoachRequest> listByCoach(Long coachId, int limit);

    /** 该学员当前 PENDING 的申请数，用于限制刷单。 */
    int countPending(Long memberId);
}