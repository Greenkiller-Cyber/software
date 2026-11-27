package com.fitmate.common.security;

import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

/**
 * JWT 签发/校验。重点验证"篡改与过期必须被拒"，而不是只看正常路径。
 */
class JwtServiceTest {

    private static final String SECRET = "test-secret-0123456789-abcdefghijklmn";

    private final JwtService jwt = new JwtService(SECRET, 3600);

    @Test
    @DisplayName("签发后能解析出 userId 与 role")
    void roundTrip() {
        String token = jwt.issue(42L, "COACH");

        CurrentUser user = jwt.parse(token);

        assertThat(user.userId()).isEqualTo(42L);
        assertThat(user.role()).isEqualTo("COACH");
        assertThat(user.isCoach()).isTrue();
    }

    @Test
    @DisplayName("被篡改的令牌 → 401")
    void rejectsTamperedToken() {
        String token = jwt.issue(1L, "MEMBER");
        String tampered = token.substring(0, token.length() - 2) + "xy";

        BizException ex = catchThrowableOfType(() -> jwt.parse(tampered), BizException.class);

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED);
    }

    @Test
    @DisplayName("用另一把密钥签发的令牌 → 401")
    void rejectsTokenSignedByAnotherKey() {
        JwtService other = new JwtService("another-secret-0123456789-abcdefghijkl", 3600);
        String token = other.issue(7L, "ADMIN");

        BizException ex = catchThrowableOfType(() -> jwt.parse(token), BizException.class);

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED);
    }

    @Test
    @DisplayName("密钥长度不足 32 字节 → 启动即失败（而不是运行期告警）")
    void rejectsShortSecret() {
        IllegalStateException ex = catchThrowableOfType(
                () -> new JwtService("too-short", 3600), IllegalStateException.class);

        assertThat(ex.getMessage()).contains("32");
    }

    @Test
    @DisplayName("过期令牌 → 401")
    void rejectsExpiredToken() throws InterruptedException {
        JwtService shortLived = new JwtService(SECRET, 1);
        String token = shortLived.issue(9L, "MEMBER");
        Thread.sleep(1100);

        BizException ex = catchThrowableOfType(() -> shortLived.parse(token), BizException.class);

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED);
    }
}