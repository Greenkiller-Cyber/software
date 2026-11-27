package com.fitmate.account.infrastructure.persistence;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fitmate.account.domain.Role;
import com.fitmate.account.domain.User;
import com.fitmate.account.domain.UserRepository;
import com.fitmate.account.domain.UserStatus;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public class UserRepositoryImpl implements UserRepository {

    private final UserMapper mapper;

    public UserRepositoryImpl(UserMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Optional<User> findByPhoneHash(String phoneHash) {
        UserDO d = mapper.selectOne(Wrappers.<UserDO>lambdaQuery()
                .eq(UserDO::getPhoneHash, phoneHash));
        return Optional.ofNullable(d).map(this::toDomain);
    }

    @Override
    public Optional<User> findById(Long id) {
        return Optional.ofNullable(mapper.selectById(id)).map(this::toDomain);
    }

    @Override
    public boolean existsByPhoneHash(String phoneHash) {
        return mapper.exists(Wrappers.<UserDO>lambdaQuery().eq(UserDO::getPhoneHash, phoneHash));
    }

    @Override
    public User create(User user, String phoneCipher) {
        UserDO d = new UserDO();
        d.setNickname(user.nickname());
        d.setPhoneCipher(phoneCipher);
        d.setPhoneHash(user.phoneHash());
        d.setPasswordHash(user.passwordHash());
        d.setRole(user.role().name());
        d.setStatus(user.status().code());
        d.setLastLoginAt(LocalDateTime.now());
        mapper.insert(d);
        d.setDeleted(0);
        return toDomain(d);
    }

    @Override
    public void touchLastLogin(Long userId) {
        UserDO d = new UserDO();
        d.setId(userId);
        d.setLastLoginAt(LocalDateTime.now());
        mapper.updateById(d);
    }

    private User toDomain(UserDO d) {
        return new User(d.getId(), d.getNickname(), d.getPhoneHash(), d.getPasswordHash(),
                Role.valueOf(d.getRole()), UserStatus.of(d.getStatus()));
    }
}