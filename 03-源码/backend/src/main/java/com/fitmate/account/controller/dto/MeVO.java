package com.fitmate.account.controller.dto;

import com.fitmate.account.domain.User;
import com.fitmate.account.domain.UserStatus;

/**
 * 当前用户信息。不含手机号（即使是自己的，也没必要下发明文）。
 */
public record MeVO(Long userId, String nickname, String role, String status) {

    public static MeVO of(User user) {
        return new MeVO(user.id(), user.nickname(), user.role().name(),
                user.status() == UserStatus.ACTIVE ? "ACTIVE" : "DISABLED");
    }
}