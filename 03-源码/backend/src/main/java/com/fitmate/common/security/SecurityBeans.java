package com.fitmate.common.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 密码编码器。只引入 spring-security-crypto（不含 starter），
 * 不接管请求过滤器链 —— 认证由 {@link AuthInterceptor} 显式完成。
 */
@Configuration
public class SecurityBeans {

    /** cost=10 与 ADR-005、数据字典（password_hash BCrypt cost=10）保持一致。 */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(10);
    }
}