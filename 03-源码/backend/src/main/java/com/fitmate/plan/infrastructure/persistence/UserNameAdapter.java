package com.fitmate.plan.infrastructure.persistence;

import com.fitmate.plan.domain.UserNamePort;
import org.springframework.stereotype.Repository;

/**
 * 昵称端口实现（基于只读 mapper）。
 */
@Repository
public class UserNameAdapter implements UserNamePort {

    private final UserNameMapper userNameMapper;

    public UserNameAdapter(UserNameMapper userNameMapper) {
        this.userNameMapper = userNameMapper;
    }

    @Override
    public String nicknameOf(Long userId) {
        if (userId == null) {
            return "未知";
        }
        String name = userNameMapper.nicknameOf(userId);
        return name == null || name.isBlank() ? "未知" : name;
    }
}