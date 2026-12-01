package com.fitmate.plan.domain;

/**
 * 训练目标。与 t_member_profile.goal、t_template.goal 的枚举保持一致。
 */
public enum TrainingGoal {
    HYPERTROPHY,
    FAT_LOSS,
    TONE,
    STRENGTH;

    public static TrainingGoal of(String value) {
        if (value == null) {
            return HYPERTROPHY;
        }
        try {
            return valueOf(value);
        } catch (IllegalArgumentException e) {
            return HYPERTROPHY;
        }
    }
}