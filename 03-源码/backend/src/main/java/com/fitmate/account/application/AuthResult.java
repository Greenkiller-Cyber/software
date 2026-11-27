package com.fitmate.account.application;

/**
 * 登录/注册成功后的返回。
 *
 * @param token            访问令牌（前端存内存或 sessionStorage，不放 localStorage 以免 XSS 直取）
 * @param expiresInSeconds 有效期（秒），前端据此提前刷新或提示重新登录
 */
public record AuthResult(String token, long expiresInSeconds, Long userId, String nickname, String role) {
}