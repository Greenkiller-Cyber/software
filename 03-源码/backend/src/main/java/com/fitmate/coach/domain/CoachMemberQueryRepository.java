package com.fitmate.coach.domain;

import java.time.LocalDate;
import java.util.List;

/**
 * "我的学员"查询端口（只读）。
 */
public interface CoachMemberQueryRepository {

    /**
     * @param from 统计起点（用于近 N 天容量）
     */
    List<CoachMemberRow> listMembers(Long coachId, LocalDate from);
}