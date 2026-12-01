package com.fitmate.coach.domain;

/**
 * 教练（只读视图：授权时校验"对方是不是一个已通过审核的教练"）。
 */
public record Coach(Long coachId, String realName, String status) {

    public boolean isActive() {
        return "ACTIVE".equals(status);
    }
}