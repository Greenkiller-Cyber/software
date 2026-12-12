package com.fitmate.account.application;

import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("登录限流：宁可让手误的人等 5 分钟，也不让字典跑一晚上")
class LoginThrottleTest {

    /** 可手动拨动的时钟：限流是按时间窗口算的，用 sleep 会让测试既慢又不稳。 */
    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-12-12T08:00:00Z");

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }
    }

    private static final String PHONE = "13800000001";
    private static final String IP = "10.0.0.7";

    @Test
    @DisplayName("连续失败 5 次后第 6 次直接被拒（429），不再消耗 BCrypt")
    void blocksAfterMaxFailures() {
        MutableClock clock = new MutableClock();
        LoginThrottle throttle = new LoginThrottle(clock);

        for (int i = 0; i < LoginThrottle.MAX_FAILURES; i++) {
            assertDoesNotThrow(() -> throttle.checkAllowed(PHONE, IP), "第 " + (i + 1) + " 次应放行");
            throttle.onFailure(PHONE, IP);
        }

        BizException ex = assertThrows(BizException.class, () -> throttle.checkAllowed(PHONE, IP));
        assertEquals(ErrorCode.TOO_MANY_REQUESTS, ex.getErrorCode());
    }

    @Test
    @DisplayName("登录成功即清零：白天手误 4 次，晚上不该被挡在门外")
    void successResetsCounter() {
        MutableClock clock = new MutableClock();
        LoginThrottle throttle = new LoginThrottle(clock);

        for (int i = 0; i < LoginThrottle.MAX_FAILURES - 1; i++) {
            throttle.onFailure(PHONE, IP);
        }
        throttle.checkAllowed(PHONE, IP);
        throttle.onSuccess(PHONE, IP);

        for (int i = 0; i < LoginThrottle.MAX_FAILURES; i++) {
            assertDoesNotThrow(() -> throttle.checkAllowed(PHONE, IP));
            throttle.onFailure(PHONE, IP);
        }
    }

    @Test
    @DisplayName("窗口滑过之后自动解封（固定窗口会在边界处产生双倍突发，所以用滑动窗口）")
    void unblocksAfterWindow() {
        MutableClock clock = new MutableClock();
        LoginThrottle throttle = new LoginThrottle(clock);

        for (int i = 0; i < LoginThrottle.MAX_FAILURES; i++) {
            throttle.onFailure(PHONE, IP);
        }
        assertThrows(BizException.class, () -> throttle.checkAllowed(PHONE, IP));

        clock.advance(LoginThrottle.WINDOW.plusSeconds(1));
        assertDoesNotThrow(() -> throttle.checkAllowed(PHONE, IP));
    }

    @Test
    @DisplayName("同一 IP 换手机号也要拦（阈值 20，比手机号宽松）：挡住拿字典横扫多账号")
    void blocksByIpAcrossPhones() {
        MutableClock clock = new MutableClock();
        LoginThrottle throttle = new LoginThrottle(clock);

        for (int i = 0; i < LoginThrottle.MAX_FAILURES_PER_IP; i++) {
            throttle.onFailure("1380000" + String.format("%04d", i), IP);
        }

        BizException ex = assertThrows(BizException.class,
                () -> throttle.checkAllowed("13900000000", IP));
        assertEquals(ErrorCode.TOO_MANY_REQUESTS, ex.getErrorCode());
    }

    @Test
    @DisplayName("IP 阈值必须比手机号宽松：代理后所有用户共享一个 IP，不能一人手误全站遭殃")
    void ipThresholdIsLooserThanPhone() {
        assertTrue(LoginThrottle.MAX_FAILURES_PER_IP > LoginThrottle.MAX_FAILURES,
                "IP 维度阈值应更宽松，否则 Nginx 后的单 IP 部署会互相误伤");
    }

    @Test
    @DisplayName("不同手机号、不同 IP 互不影响（限流不能误伤其他用户）")
    void isolatesKeys() {
        MutableClock clock = new MutableClock();
        LoginThrottle throttle = new LoginThrottle(clock);

        for (int i = 0; i < LoginThrottle.MAX_FAILURES; i++) {
            throttle.onFailure(PHONE, IP);
        }

        assertDoesNotThrow(() -> throttle.checkAllowed("13900000002", "10.0.0.8"));
    }
}