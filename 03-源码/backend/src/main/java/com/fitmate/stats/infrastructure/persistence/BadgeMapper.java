package com.fitmate.stats.infrastructure.persistence;

import com.fitmate.stats.domain.Badge;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 徽章 SQL。
 *
 * <p>"授予"用 `INSERT IGNORE`：唯一键 `uk_member_badge(member_id, badge_id)` 是幂等的唯一保证，
 * 命中重复时返回 0 行。**不先查再插** —— 并发（同一会员两笔训练同时结束）下先查再插会双发。
 */
@Mapper
public interface BadgeMapper {

    @Select("""
            SELECT id, code, name, condition_desc AS conditionDesc, icon_url AS iconUrl
              FROM t_badge
             ORDER BY id
            """)
    List<Badge> findAll();

    @Select("""
            SELECT b.code AS code, mb.earned_at AS earnedAt
              FROM t_member_badge mb
              JOIN t_badge b ON b.id = mb.badge_id
             WHERE mb.member_id = #{memberId}
            """)
    List<EarnedRow> findEarned(@Param("memberId") Long memberId);

    @Insert("""
            INSERT IGNORE INTO t_member_badge (member_id, badge_id, earned_at)
            VALUES (#{memberId}, #{badgeId}, NOW())
            """)
    int insert(@Param("memberId") Long memberId, @Param("badgeId") Long badgeId);

    /**
     * 三个指标一次取回：训练次数、累计容量、覆盖肌群数。
     * 肌群数走 set_record → session → exercise 三表，只算已结束的会话。
     */
    @Select("""
            SELECT (SELECT COUNT(*) FROM t_workout_session
                     WHERE member_id = #{memberId} AND status = 'FINISHED')            AS sessions,
                   (SELECT COALESCE(SUM(tonnage), 0) FROM t_daily_stat
                     WHERE member_id = #{memberId})                                    AS tonnage,
                   (SELECT COUNT(DISTINCT e.muscle_group)
                      FROM t_set_record r
                      JOIN t_workout_session s ON s.id = r.session_id
                      JOIN t_exercise e        ON e.id = r.exercise_id
                     WHERE s.member_id = #{memberId}
                       AND s.status = 'FINISHED'
                       AND e.deleted = 0)                                              AS muscleGroups
            """)
    BadgeMetricRow findMetric(@Param("memberId") Long memberId);

    @Select("""
            SELECT stat_date AS statDate
              FROM t_daily_stat
             WHERE member_id = #{memberId}
             ORDER BY stat_date DESC
             LIMIT #{limit}
            """)
    List<BadgeMetricRow.DateRow> findRecentDates(@Param("memberId") Long memberId,
                                                 @Param("limit") int limit);

    /** 已获得徽章的行（编码 + 获得时间）。 */
    class EarnedRow {
        private String code;
        private LocalDateTime earnedAt;

        public String getCode() {
            return code;
        }

        public void setCode(String code) {
            this.code = code;
        }

        public LocalDateTime getEarnedAt() {
            return earnedAt;
        }

        public void setEarnedAt(LocalDateTime earnedAt) {
            this.earnedAt = earnedAt;
        }
    }
}