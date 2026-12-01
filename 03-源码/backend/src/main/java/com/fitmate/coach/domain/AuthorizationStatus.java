package com.fitmate.coach.domain;

/**
 * 授权状态。
 *
 * <p>注意 ACTIVE 与"是否过期"是两件事：过期靠 `expire_at` 判断，不依赖定时任务把状态刷成 EXPIRED。
 * 定时任务只是为了让看板好读，判定时以时间为准 —— 这样即使任务没跑，也不会把过期授权当成有效。
 */
public enum AuthorizationStatus {
    ACTIVE,
    REVOKED,
    EXPIRED
}