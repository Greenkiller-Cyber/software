package com.fitmate.admin.application.dto;

import com.fitmate.admin.domain.CoachBrief;

import java.time.LocalDateTime;

/**
 * 教练看自己的资质状态（提交后刷新、驳回后看理由）。
 *
 * @param coachId       教练 ID（= 用户 ID）
 * @param realName      姓名
 * @param status        PENDING / ACTIVE / REJECTED / SUSPENDED
 * @param certifications 资质证明
 * @param years         从业年限
 * @param intro         简介
 * @param canSubmit     前端据此决定"提交/重提"按钮能不能点
 * @param reviewComment 最近一次审核意见（驳回时是理由），没有则为 null
 * @param reviewedAt    最近一次处理时间
 */
public record CoachQualificationVO(Long coachId,
                                   String realName,
                                   String status,
                                   String certifications,
                                   Integer years,
                                   String intro,
                                   boolean canSubmit,
                                   String reviewComment,
                                   LocalDateTime reviewedAt) {

    public static CoachQualificationVO of(CoachBrief brief, String reviewComment, LocalDateTime reviewedAt) {
        return new CoachQualificationVO(brief.coachId(), brief.realName(), brief.status(),
                brief.certifications(), brief.years(), brief.intro(), brief.canSubmit(),
                reviewComment, reviewedAt);
    }
}