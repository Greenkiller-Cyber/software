package com.fitmate.common.security;

import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 认证拦截器：解析 {@code Authorization: Bearer <token>} 并写入 {@link RequestContext}。
 *
 * <p>拦截范围由 {@link WebMvcConfig} 指定，登录/注册/健康检查不拦截。
 * 越权（角色、数据归属、授权关系）不在这里判断 —— 拦截器只知道"你是谁"，不知道"你能看什么"，
 * 后者属于业务规则，放在 application 层才可测试。
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    private static final String HEADER = "Authorization";
    private static final String PREFIX = "Bearer ";

    private final JwtService jwtService;

    public AuthInterceptor(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String header = request.getHeader(HEADER);
        if (header == null || header.isBlank()) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "缺少访问令牌");
        }
        if (!header.startsWith(PREFIX)) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "令牌格式不正确");
        }
        RequestContext.set(jwtService.parse(header.substring(PREFIX.length()).trim()));
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        // ThreadLocal 必须清理：线程池复用会把上一个请求的身份带给下一个请求
        RequestContext.clear();
    }
}