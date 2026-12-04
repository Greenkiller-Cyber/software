package com.fitmate.admin.application.dto;

import com.fitmate.admin.domain.TemplateBrief;

/**
 * 模板条目（教练看自己的、管理员看全部）。
 *
 * @param id          模板 ID
 * @param name        模板名
 * @param goal        适配目标
 * @param daysPerWeek 每周天数
 * @param status      审核流状态
 * @param version     版本号
 * @param submittable 当前是否可提交审核（前端据此决定按钮是否可点）
 */
public record TemplateBriefVO(Long id,
                              String name,
                              String goal,
                              int daysPerWeek,
                              String status,
                              int version,
                              boolean submittable) {

    public static TemplateBriefVO from(TemplateBrief brief) {
        return new TemplateBriefVO(brief.id(), brief.name(), brief.goal(), brief.daysPerWeek(),
                brief.status(), brief.version(), brief.isSubmittable());
    }
}