package com.fitmate.account.application;

import com.fitmate.account.domain.MemberProfileRepository;
import com.fitmate.account.domain.Role;
import com.fitmate.account.domain.User;
import com.fitmate.account.domain.UserRepository;
import com.fitmate.account.domain.UserStatus;
import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import com.fitmate.common.security.JwtService;
import com.fitmate.common.security.PhoneCodec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.regex.Pattern;

/**
 * 认证用例：登录、注册、查当前用户。
 *
 * <p>两个安全细节值得注意：
 * <ol>
 *   <li><b>不区分"手机号不存在"与"密码错误"</b>，统一返回 401，避免被用来枚举已注册手机号；</li>
 *   <li>用户不存在时仍然执行一次 BCrypt 比对（对着假哈希），
 *       让两条分支耗时接近，避免通过响应时间判断手机号是否注册。</li>
 * </ol>
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final Pattern PHONE_PATTERN = Pattern.compile("^1[3-9]\\d{9}$");
    private static final int PASSWORD_MIN = 8;
    private static final int PASSWORD_MAX = 64;
    private static final int NICKNAME_MAX = 16;

    /**
     * 用户不存在时用于耗散时间的假哈希（明文不对应任何真实账号）。
     */
    private static final String DUMMY_HASH =
            "$2a$10$EO7ZabKg195jqK/c3zBZ6.iPlGMqwR.Q3nAv01uf2sX7Ypd3uRhmW";

    private final UserRepository userRepository;
    private final MemberProfileRepository memberProfileRepository;
    private final PasswordEncoder passwordEncoder;
    private final PhoneCodec phoneCodec;
    private final LoginThrottle loginThrottle;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository,
                       MemberProfileRepository memberProfileRepository,
                       PasswordEncoder passwordEncoder,
                       PhoneCodec phoneCodec,
                       JwtService jwtService,
                       LoginThrottle loginThrottle) {
        this.userRepository = userRepository;
        this.memberProfileRepository = memberProfileRepository;
        this.passwordEncoder = passwordEncoder;
        this.phoneCodec = phoneCodec;
        this.jwtService = jwtService;
        this.loginThrottle = loginThrottle;
    }

    /**
     * 登录。注意<b>不能</b>标 readOnly：本方法会更新 last_login_at，
     * 只读事务下连接被设为 read-only，MySQL 会直接拒绝写入。
     */
    @Transactional
    public AuthResult login(LoginCommand command, String clientIp) {
        String phone = normalizePhone(command.phone());
        String rawPassword = command.password() == null ? "" : command.password();

        // 先查限流再碰密码：超限时连 BCrypt 都不做，否则限流反而成了攻击者的算力放大器
        loginThrottle.checkAllowed(phone, clientIp);

        User user = userRepository.findByPhoneHash(phoneCodec.hash(phone)).orElse(null);
        if (user == null) {
            // 消耗一次同等成本的哈希运算，抹平"手机号未注册"的响应时间差异
            passwordEncoder.matches(rawPassword, DUMMY_HASH);
            loginThrottle.onFailure(phone, clientIp);
            throw new BizException(ErrorCode.UNAUTHORIZED, "手机号或密码错误");
        }
        if (!passwordEncoder.matches(rawPassword, user.passwordHash())) {
            loginThrottle.onFailure(phone, clientIp);
            throw new BizException(ErrorCode.UNAUTHORIZED, "手机号或密码错误");
        }
        if (!user.canLogin()) {
            throw new BizException(ErrorCode.FORBIDDEN, "账号已被禁用，请联系管理员");
        }
        loginThrottle.onSuccess(phone, clientIp);
        userRepository.touchLastLogin(user.id());
        log.info("登录成功 userId={} role={}", user.id(), user.role());
        return toResult(user);
    }

    /**
     * 注册即登录：注册成功后直接返回令牌，省掉一次往返。
     * 事务边界覆盖"建用户 + 建默认档案"，两者必须同时成功。
     */
    @Transactional
    public AuthResult register(RegisterCommand command) {
        String phone = validatePhone(command.phone());
        validatePassword(command.password());
        String nickname = validateNickname(command.nickname());
        String phoneHash = phoneCodec.hash(phone);

        if (userRepository.existsByPhoneHash(phoneHash)) {
            throw new BizException(ErrorCode.CONFLICT, "该手机号已注册，请直接登录");
        }

        User draft = new User(null, nickname, phoneHash,
                passwordEncoder.encode(command.password()), Role.MEMBER, UserStatus.ACTIVE);
        User created = userRepository.create(draft, phoneCodec.encrypt(phone));
        memberProfileRepository.createDefault(created.id());

        log.info("注册成功 userId={}", created.id());
        return toResult(created);
    }

    @Transactional(readOnly = true)
    public User requireUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "用户不存在"));
    }

    private AuthResult toResult(User user) {
        String token = jwtService.issue(user.id(), user.role().name());
        return new AuthResult(token, jwtService.ttlSeconds(), user.id(), user.nickname(), user.role().name());
    }

    private String normalizePhone(String phone) {
        if (phone == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "手机号不能为空");
        }
        return phone.trim();
    }

    private String validatePhone(String phone) {
        String normalized = normalizePhone(phone);
        if (!PHONE_PATTERN.matcher(normalized).matches()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "手机号格式不正确");
        }
        return normalized;
    }

    private void validatePassword(String password) {
        if (password == null || password.length() < PASSWORD_MIN || password.length() > PASSWORD_MAX) {
            throw new BizException(ErrorCode.PARAM_INVALID,
                    "密码长度需在 " + PASSWORD_MIN + "–" + PASSWORD_MAX + " 位之间");
        }
    }

    private String validateNickname(String nickname) {
        String trimmed = nickname == null ? "" : nickname.trim();
        if (trimmed.isEmpty() || trimmed.length() > NICKNAME_MAX) {
            throw new BizException(ErrorCode.PARAM_INVALID, "昵称长度需在 1–" + NICKNAME_MAX + " 个字符之间");
        }
        return trimmed;
    }
}