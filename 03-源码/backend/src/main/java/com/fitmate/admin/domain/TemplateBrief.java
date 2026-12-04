package com.fitmate.admin.domain;

/**
 * 模板的审核视图（只读）。
 *
 * <p>审核需要的信息比"能不能提交"多一点：管理员要看到**模板叫什么、适配什么目标、每周几天**
 * 才能判断该不该上架。这些字段跟着这个视图一起带出来，避免管理端为每条工单再查一次。
 *
 * @param id           模板 ID
 * @param ownerId      创建者 ID
 * @param status       模板当前状态：DRAFT / PENDING / APPROVED / REJECTED / PUBLISHED / OFFLINE
 * @param version      版本号，驳回后重提会 +1
 * @param name         模板名
 * @param goal         适配目标：HYPERTROPHY / FAT_LOSS / TONE / STRENGTH
 * @param daysPerWeek  每周训练天数
 */
public record TemplateBrief(Long id, Long ownerId, String status, int version,
                            String name, String goal, int daysPerWeek) {

    /** 只有草稿与被驳回的模板可以提交审核。 */
    public boolean isSubmittable() {
        return "DRAFT".equals(status) || "REJECTED".equals(status);
    }

    public boolean isPending() {
        return "PENDING".equals(status);
    }

    /** 只有已上架的模板可以下架。 */
    public boolean isPublished() {
        return "PUBLISHED".equals(status);
    }

    /** 给管理端看的一行说明：增肌 · 每周 3 练。 */
    public String subtitle() {
        return goal + " · 每周 " + daysPerWeek + " 练";
    }
}