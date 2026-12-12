package com.fitmate.account.application;

import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 登录失败限流（防暴力枚举密码）。
 *
 * <p>为什么需要：登录接口对匿名开放，BCrypt 让单次校验约 100ms，但**没有上限**就意味着
 * 攻击者可以用字典慢慢跑 —— 一个弱密码账号迟早会被撞开。限流是这一层唯一的成本约束。
 *
 * <p>为什么按「手机号 + 客户端 IP」双维度：只按手机号，攻击者可以换手机号刷同一批弱密码；
 * 只按 IP，对方换个出口 IP 就绕过，但能挡住绝大多数脚本。两个维度任一超限即拒绝。
 *
 * <p>为什么放内存而不是 Redis：单实例部署（ADR-006），多实例时这个表会各算各的 —— 这一点
 * 在说明书 §7.5 已按已知边界写明。真要上多实例，换成 Redis 计数器即可，接口不变。
 *
 * <p>为什么用滑动窗口而不是固定窗口：固定窗口在边界处会有 2 倍突发（23:59 打满，00:00 又满），
 * 滑动窗口只需要记时间戳，代码更短也更准。
 */
@Component
public class LoginThrottle {

    /** 同手机号窗口内允许的失败次数。5 次约等于"手误 4 次还能自救，第 5 次开始冷静 5 分钟"。 */
    static final int MAX_FAILURES = 5;

    /**
     * 同 IP 窗口内允许的失败次数，刻意比手机号宽松 4 倍。
     *
     * <p>为什么不也设成 5：部署在 Nginx 后面时，若没有正确解析 `X-Forwarded-For`，
     * 所有用户共享同一个来源 IP —— 阈值太紧会变成"一个人手误，全站登不上"。
     * 20 次仍然能挡住脚本按字典横扫多个账号，但把误伤面压到可接受。
     */
    static final int MAX_FAILURES_PER_IP = 20;

    /** 窗口长度。 */
    static final Duration WINDOW = Duration.ofMinutes(5);

    /** 单实例内存上限：正常用户量下远达不到，纯粹是防止被刷爆内存。 */
    private static final int MAX_KEYS = 10_000;

    private static final String PHONE_PREFIX = "p:";
    private static final String IP_PREFIX = "i:";

    private final Clock clock;
    private final Map<String, Deque<Instant>> failures = new ConcurrentHashMap<>();

    public LoginThrottle() {
        this(Clock.systemUTC());
    }

    /** 供测试注入固定时钟，避免用 sleep 等真实时间。 */
    LoginThrottle(Clock clock) {
        this.clock = clock;
    }

    /**
     * 在**校验密码之前**调用：已超限就直接拒绝，不再消耗一次 BCrypt 运算
     * （否则限流反而成了放大器 —— 攻击者仍然让服务端做哈希）。
     */
    public void checkAllowed(String phone, String clientIp) {
        if (denied(PHONE_PREFIX + phone, MAX_FAILURES) || denied(IP_PREFIX + clientIp, MAX_FAILURES_PER_IP)) {
            throw new BizException(ErrorCode.TOO_MANY_REQUESTS,
                    "登录失败次数过多，请 " + WINDOW.toMinutes() + " 分钟后再试");
        }
    }

    /** 登录成功后清零：避免"白天手误四次、晚上正常登录被拒"。 */
    public void onSuccess(String phone, String clientIp) {
        failures.remove(PHONE_PREFIX + phone);
        if (clientIp != null) {
            failures.remove(IP_PREFIX + clientIp);
        }
    }

    /** 登录失败后记账。 */
    public void onFailure(String phone, String clientIp) {
        record(PHONE_PREFIX + phone);
        if (clientIp != null && !clientIp.isBlank()) {
            record(IP_PREFIX + clientIp);
        }
    }

    private boolean denied(String key, int maxFailures) {
        Deque<Instant> stamps = failures.get(key);
        if (stamps == null) {
            return false;
        }
        synchronized (stamps) {
            prune(stamps);
            return stamps.size() >= maxFailures;
        }
    }

    private void record(String key) {
        if (failures.size() > MAX_KEYS) {
            // 兜底：宁可让攻击者多试几次，也不能把服务端内存打满
            failures.clear();
        }
        Deque<Instant> stamps = failures.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (stamps) {
            prune(stamps);
            stamps.addLast(clock.instant());
        }
    }

    private void prune(Deque<Instant> stamps) {
        Instant threshold = clock.instant().minus(WINDOW);
        while (!stamps.isEmpty() && stamps.peekFirst().isBefore(threshold)) {
            stamps.pollFirst();
        }
    }
}