package com.fitmate.account.controller.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 注册请求。角色不在请求中 —— 注册出来的账号一律是 MEMBER（教练需资质审核，FR-17）。
 */
public record RegisterRequest(
        @NotBlank(message = "手机号不能为空")
        String phone,

        @NotBlank(message = "密码不能为空")
        @Size(min = 8, max = 64, message = "密码长度需在 8–64 位之间")
        String password,

        @NotBlank(message = "昵称不能为空")
        @Size(max = 16, message = "昵称最多 16 个字符")
        String nickname
) {
}