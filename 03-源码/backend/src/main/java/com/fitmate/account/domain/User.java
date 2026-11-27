package com.fitmate.account.domain;

/**
 * 用户（认证主体）。
 *
 * <p>字段刻意精简：只保留认证与展示所需的信息。
 * 手机号明文<b>不在</b>领域对象中 —— 需要时由基础设施层解密，避免明文在内存里到处流转。
 *
 * @param phoneHash    手机号哈希（查询键）
 * @param passwordHash BCrypt 哈希
 */
public record User(
        Long id,
        String nickname,
        String phoneHash,
        String passwordHash,
        Role role,
        UserStatus status
) {

    public boolean canLogin() {
        return status == UserStatus.ACTIVE;
    }
}