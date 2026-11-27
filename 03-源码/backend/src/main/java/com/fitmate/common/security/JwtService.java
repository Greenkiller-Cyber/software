package com.fitmate.common.security;

import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

/**
 * JWT 签发与校验（HS256，无状态，见 ADR-005）。
 *
 * <p>启动时校验密钥长度：HS256 要求 ≥256 bit，密钥太短是"看起来能用、实际可被爆破"的典型隐患，
 * 因此这里选择<b>启动即失败</b>，而不是运行期告警。
 */
@Component
public class JwtService {

    private static final Logger log = LoggerFactory.getLogger(JwtService.class);
    private static final String CLAIM_ROLE = "role";
    private static final String DEV_DEFAULT_SECRET = "dev-only-secret-change-me-please-0123456789";
    private static final int MIN_SECRET_BYTES = 32;

    private final SecretKey key;
    private final long ttlSeconds;

    public JwtService(@Value("${fitmate.security.jwt-secret}") String secret,
                      @Value("${fitmate.security.jwt-ttl-seconds:7200}") long ttlSeconds) {
        byte[] bytes = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "fitmate.security.jwt-secret 至少需要 " + MIN_SECRET_BYTES + " 字节（当前 " + bytes.length + " 字节）");
        }
        if (DEV_DEFAULT_SECRET.equals(secret)) {
            log.warn("正在使用开发默认 JWT 密钥，部署前必须通过环境变量 JWT_SECRET 覆盖");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
        this.ttlSeconds = ttlSeconds;
    }

    /**
     * 签发令牌。载荷只放 userId 与 role —— 不放手机号、昵称等个人信息，
     * JWT 是明文可解码的，放进去等于泄露。
     */
    public String issue(Long userId, String role) {
        Instant now = Instant.now();
        return Jwts.builder()
                .setSubject(String.valueOf(userId))
                .claim(CLAIM_ROLE, role)
                .setIssuedAt(Date.from(now))
                .setExpiration(Date.from(now.plusSeconds(ttlSeconds)))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    /**
     * 解析并校验令牌。任何异常（过期、签名不符、格式错）都统一转 401，
     * 不向调用方区分原因 —— 减少可用于探测的信息。
     */
    public CurrentUser parse(String token) {
        try {
            Claims claims = Jwts.parserBuilder().setSigningKey(key).build()
                    .parseClaimsJws(token).getBody();
            return new CurrentUser(Long.valueOf(claims.getSubject()), claims.get(CLAIM_ROLE, String.class));
        } catch (ExpiredJwtException e) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "登录已过期，请重新登录");
        } catch (JwtException | IllegalArgumentException e) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "登录状态无效");
        }
    }

    public long ttlSeconds() {
        return ttlSeconds;
    }
}