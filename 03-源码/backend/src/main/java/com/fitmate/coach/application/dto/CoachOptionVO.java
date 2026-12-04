package com.fitmate.coach.application.dto;

import com.fitmate.coach.domain.CoachOption;

/**
 * 可授权教练选项。
 *
 * @param coachId  教练 ID
 * @param realName 姓名
 * @param years    从业年限
 * @param intro    简介
 */
public record CoachOptionVO(Long coachId, String realName, int years, String intro) {

    public static CoachOptionVO from(CoachOption option) {
        return new CoachOptionVO(option.coachId(), option.realName(), option.years(), option.intro());
    }
}