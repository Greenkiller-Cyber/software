package com.fitmate.common.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 安全响应头。
 *
 * <p>三个头都很便宜，但挡的是真实存在的攻击面：
 * <ul>
 *   <li>{@code X-Content-Type-Options: nosniff} —— 浏览器不再"猜"内容类型。上传目录里
 *       即使混进了一个伪装成图片的 HTML，浏览器也不会把它当网页执行；</li>
 *   <li>{@code X-Frame-Options: DENY} —— 禁止被 iframe 嵌套，挡住点击劫持；</li>
 *   <li>{@code Referrer-Policy: no-referrer} —— 跨站跳转时不把本站地址（含查询串）带出去。</li>
 * </ul>
 *
 * <p>没有加 CSP：前端是 SPA，入口 HTML 由 Nginx 直接发，本服务只发 `application/json`，
 * 在这里加 CSP 既管不到页面，又容易和前端构建产物打架 —— 声明的安全边界要和实际负责的边界一致。
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SecurityHeadersFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-Frame-Options", "DENY");
        response.setHeader("Referrer-Policy", "no-referrer");
        filterChain.doFilter(request, response);
    }
}