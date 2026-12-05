package com.fitmate.admin.infrastructure.persistence;

import lombok.Data;

/**
 * 教练资质行的投影（审核模块专用）。
 */
@Data
public class CoachReviewView {

    private Long coachId;

    private String realName;

    private String status;

    private String certifications;

    private Integer years;

    private String intro;

    private Long auditTaskId;
}