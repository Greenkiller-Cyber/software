package com.fitmate.coach.domain;

/**
 * 授权可见范围。
 *
 * <p>SUMMARY 只给聚合数字（容量、组数、天数），DETAIL 才给逐日明细 ——
 * 这是"隐私分级"的具体落点：用户可以把"我练了多少"给教练看，但不一定想给"我哪天练了什么"。
 */
public enum AuthorizationScope {
    SUMMARY,
    DETAIL;

    public static AuthorizationScope of(String value) {
        if (value == null) {
            return SUMMARY;
        }
        try {
            return valueOf(value);
        } catch (IllegalArgumentException e) {
            return SUMMARY;
        }
    }
}