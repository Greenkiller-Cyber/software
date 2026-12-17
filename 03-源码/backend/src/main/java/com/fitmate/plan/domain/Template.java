package com.fitmate.plan.domain;

/**
 * 训练模板。
 *
 * <p>以前这里是"只读视图"（生成计划只需要名字与目标），教练端加上增删改之后
 * 它必须带上归属与状态：只有创建者能改、只有草稿/被驳回的能改。
 */
public record Template(
        Long id,
        Long ownerId,
        String name,
        String description,
        TrainingGoal goal,
        int daysPerWeek,
        String status,
        int version
) {

    /** 草稿或被驳回的模板才允许编辑：已提交审核的改了就说不清审核的是哪一版。 */
    public boolean isEditableStatus() {
        return "DRAFT".equals(status) || "REJECTED".equals(status);
    }

    public boolean isPublished() {
        return "PUBLISHED".equals(status);
    }

    public boolean ownedBy(Long userId) {
        return ownerId != null && ownerId.equals(userId);
    }
}