package com.fitmate.account.domain;

import java.util.Optional;

/**
 * 用户仓储端口。
 */
public interface UserRepository {

    Optional<User> findByPhoneHash(String phoneHash);

    Optional<User> findById(Long id);

    boolean existsByPhoneHash(String phoneHash);

    /**
     * 新建用户。phoneCipher 单独传入：它是存储细节，不属于领域对象。
     *
     * @return 带数据库生成 ID 的用户
     */
    User create(User user, String phoneCipher);

    void touchLastLogin(Long userId);
}