package com.fitmate.common.security;

/**
 * 当前请求的调用者身份。
 *
 * <p>放在 common 层是为了让任何模块都能读取，但它**不承载权限判断**：
 * 判定逻辑在各模块的 application 层（三段式：角色 × 归属 × 授权），见 ADR-005。
 *
 * @param userId 用户 ID
 * @param role   角色基线（MEMBER / COACH / ADMIN）
 */
public record CurrentUser(Long userId, String role) {

    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }

    public boolean isCoach() {
        return "COACH".equals(role);
    }
}