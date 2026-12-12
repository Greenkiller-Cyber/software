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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

/**
 * 认证用例：登录的三条失败分支、注册的唯一性与默认档案。
 */
class AuthServiceTest {

    private static final String PHONE = "13800000001";
    private static final String RAW_PASSWORD = "fitmate123";

    private FakeUserRepository userRepository;
    private FakeMemberProfileRepository profileRepository;
    private AuthService authService;
    private PhoneCodec phoneCodec;
    private PasswordEncoder encoder;

    @BeforeEach
    void setUp() {
        userRepository = new FakeUserRepository();
        profileRepository = new FakeMemberProfileRepository();
        phoneCodec = new PhoneCodec("test-salt", "test-key");
        // 测试里用 cost=4 加速；生产为 10（SecurityBeans）
        encoder = new BCryptPasswordEncoder(4);
        JwtService jwt = new JwtService("test-secret-0123456789-abcdefghijklmn", 3600);
        authService = new AuthService(userRepository, profileRepository, encoder, phoneCodec, jwt,
                new LoginThrottle(Clock.fixed(Instant.parse("2026-12-12T08:00:00Z"), ZoneOffset.UTC)));
    }

    @Test
    @DisplayName("登录成功：返回令牌与角色")
    void loginSuccess() {
        seedUser(Role.MEMBER, UserStatus.ACTIVE);

        AuthResult result = authService.login(new LoginCommand(PHONE, RAW_PASSWORD), "127.0.0.1");

        assertThat(result.token()).isNotBlank();
        assertThat(result.role()).isEqualTo("MEMBER");
        assertThat(result.nickname()).isEqualTo("张伟");
        assertThat(result.expiresInSeconds()).isEqualTo(3600);
    }

    @Test
    @DisplayName("密码错误 → 401，且提示不暴露账号是否存在")
    void loginWrongPassword() {
        seedUser(Role.MEMBER, UserStatus.ACTIVE);

        BizException ex = catchThrowableOfType(
                () -> authService.login(new LoginCommand(PHONE, "wrong-password"), "127.0.0.1"), BizException.class);

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED);
        assertThat(ex.getMessage()).isEqualTo("手机号或密码错误");
    }

    @Test
    @DisplayName("手机号未注册 → 同样的 401 与同样的提示（防枚举）")
    void loginUnknownPhone() {
        BizException ex = catchThrowableOfType(
                () -> authService.login(new LoginCommand("13900000000", RAW_PASSWORD), "10.0.0.9"), BizException.class);

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED);
        assertThat(ex.getMessage()).isEqualTo("手机号或密码错误");
    }

    @Test
    @DisplayName("账号被禁用 → 403（密码正确也不放行）")
    void loginDisabledUser() {
        seedUser(Role.MEMBER, UserStatus.DISABLED);

        BizException ex = catchThrowableOfType(
                () -> authService.login(new LoginCommand(PHONE, RAW_PASSWORD), "127.0.0.1"), BizException.class);

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN);
    }

    @Test
    @DisplayName("注册成功：手机号以哈希入库、角色固定 MEMBER、默认档案被创建")
    void registerSuccess() {
        AuthResult result = authService.register(new RegisterCommand("13700000001", "password123", "新用户"));

        assertThat(result.token()).isNotBlank();
        assertThat(result.role()).isEqualTo("MEMBER");

        User saved = userRepository.saved.get(0);
        assertThat(saved.phoneHash()).isEqualTo(phoneCodec.hash("13700000001"));
        assertThat(saved.phoneHash()).isNotEqualTo("13700000001");
        assertThat(saved.passwordHash()).isNotEqualTo("password123");
        assertThat(profileRepository.created).containsExactly(result.userId());
    }

    @Test
    @DisplayName("重复手机号注册 → 409")
    void registerDuplicatePhone() {
        authService.register(new RegisterCommand("13700000002", "password123", "甲"));

        BizException ex = catchThrowableOfType(
                () -> authService.register(new RegisterCommand("13700000002", "password123", "乙")),
                BizException.class);

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.CONFLICT);
    }

    @Test
    @DisplayName("手机号格式非法 → 400")
    void registerInvalidPhone() {
        BizException ex = catchThrowableOfType(
                () -> authService.register(new RegisterCommand("12345", "password123", "丙")),
                BizException.class);

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PARAM_INVALID);
    }

    @Test
    @DisplayName("密码过短 → 400")
    void registerShortPassword() {
        BizException ex = catchThrowableOfType(
                () -> authService.register(new RegisterCommand("13700000003", "1234", "丁")),
                BizException.class);

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PARAM_INVALID);
    }

    private void seedUser(Role role, UserStatus status) {
        userRepository.store.put(phoneCodec.hash(PHONE), new User(1L, "张伟", phoneCodec.hash(PHONE),
                encoder.encode(RAW_PASSWORD), role, status));
    }

    // ---------------- 伪实现 ----------------

    static class FakeUserRepository implements UserRepository {
        final Map<String, User> store = new HashMap<>();
        final List<User> saved = new ArrayList<>();
        private long sequence = 100;

        @Override
        public Optional<User> findByPhoneHash(String phoneHash) {
            return Optional.ofNullable(store.get(phoneHash));
        }

        @Override
        public Optional<User> findById(Long id) {
            return store.values().stream().filter(u -> u.id().equals(id)).findFirst();
        }

        @Override
        public boolean existsByPhoneHash(String phoneHash) {
            return store.containsKey(phoneHash);
        }

        @Override
        public User create(User user, String phoneCipher) {
            User created = new User(++sequence, user.nickname(), user.phoneHash(),
                    user.passwordHash(), user.role(), user.status());
            store.put(created.phoneHash(), created);
            saved.add(created);
            return created;
        }

        @Override
        public void touchLastLogin(Long userId) {
        }
    }

    static class FakeMemberProfileRepository implements MemberProfileRepository {
        final List<Long> created = new ArrayList<>();

        @Override
        public void createDefault(Long memberId) {
            created.add(memberId);
        }

        @Override
        public java.util.Optional<com.fitmate.account.domain.MemberProfile> find(Long memberId) {
            // 账号测试不关心档案读取；计划模块的测试有自己的假实现
            return java.util.Optional.empty();
        }
    }
}