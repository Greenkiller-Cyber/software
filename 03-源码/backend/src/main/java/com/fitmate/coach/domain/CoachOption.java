package com.fitmate.coach.domain;

/**
 * 可授权的教练选项（会员授权表单用）。
 *
 * @param coachId  教练 ID
 * @param realName 姓名
 * @param years    从业年限
 * @param intro    简介
 */
public record CoachOption(Long coachId, String realName, int years, String intro) {
}