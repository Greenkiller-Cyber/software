package com.fitmate.common.security;

import jakarta.servlet.http.HttpServletRequest;

/**
 * 解析客户端 IP。
 *
 * <p>为什么不能直接用 {@code getRemoteAddr()}：生产部署在 Nginx 后面，它返回的是反向代理的地址
 * （通常是 127.0.0.1）—— 所有用户共享同一个 key，任何一个人连续输错密码都会把全站锁在门外。
 * Nginx 会把真实来源写进 `X-Forwarded-For`，取第一段（最靠近客户端的那一跳）。
 *
 * <p>边界：`X-Forwarded-For` 是客户端可伪造的。因此它**只用于限流的辅助维度**，
 * 手机号维度才是主判据；伪造这个头最多让自己绕过 IP 统计，绕不过手机号统计。
 * 若将来不经代理直接暴露服务，应把这里改成只信 remoteAddr（或用容器提供的可信代理配置）。
 */
public final class ClientIp {

    private ClientIp() {
    }

    public static String of(HttpServletRequest request) {
        if (request == null) {
            return "unknown";
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            String first = forwarded.split(",")[0].trim();
            if (!first.isEmpty()) {
                return first;
            }
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        return request.getRemoteAddr();
    }
}
