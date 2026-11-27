package com.fitmate.account.domain;

/**
 * 账号状态。数据库存 1/0/2，领域层用枚举，避免魔法数字散落到各处。
 */
public enum UserStatus {

    ACTIVE(1),
    DISABLED(0),
    PENDING_DELETE(2);

    private final int code;

    UserStatus(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }

    public static UserStatus of(Integer code) {
        if (code == null) {
            return DISABLED;
        }
        for (UserStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        return DISABLED;
    }
}