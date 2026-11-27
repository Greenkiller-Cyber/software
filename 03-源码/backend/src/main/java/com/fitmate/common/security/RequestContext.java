package com.fitmate.common.security;

import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;

/**
 * 请求级身份上下文（ThreadLocal）。
 *
 * <p>由 {@link AuthInterceptor} 写入、请求结束时清理。
 * <b>不属于安全边界</b>：真正的鉴权在拦截器解析 token 时完成，
 * 这里只是为了免去每个方法都传 userId 参数。
 */
public final class RequestContext {

    private static final ThreadLocal<CurrentUser> HOLDER = new ThreadLocal<>();

    private RequestContext() {
    }

    public static void set(CurrentUser user) {
        HOLDER.set(user);
    }

    public static void clear() {
        HOLDER.remove();
    }

    /**
     * 取当前用户。未认证时抛 401 —— 正常流程不会走到这里，
     * 因为拦截器已经拦截；若出现说明有路径漏配拦截规则。
     */
    public static CurrentUser current() {
        CurrentUser user = HOLDER.get();
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "未获取到登录状态");
        }
        return user;
    }

    public static Long currentUserId() {
        return current().userId();
    }
}