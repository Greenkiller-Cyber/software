package com.fitmate.exercise.application.dto;

/**
 * 动作视图对象。对外只暴露展示所需字段，不直接返回领域对象，
 * 避免后续领域模型演进时污染 API 契约。
 *
 * @param tips    动作要领（文字版，FR-06）
 * @param demoUrl 示范素材地址（图片/GIF/短视频均可，可空；FR-06）
 */
public record ExerciseVO(
        Long id,
        String name,
        String muscleGroup,
        String muscleGroupLabel,
        String equipment,
        String equipmentLabel,
        int difficulty,
        String tips,
        String demoUrl,
        /** 管理端需要区分启用/停用，会员端只会拿到启用的 */
        boolean enabled
) {
}