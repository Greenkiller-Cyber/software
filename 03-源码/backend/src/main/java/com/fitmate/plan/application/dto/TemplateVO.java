package com.fitmate.plan.application.dto;

import java.util.List;

/**
 * 模板视图（供"换一个模板"页面展示）。
 */
public record TemplateVO(
        Long id,
        String name,
        String goal,
        int daysPerWeek
) {
    public static List<TemplateVO> of(List<com.fitmate.plan.domain.Template> templates) {
        return templates.stream()
                .map(t -> new TemplateVO(t.id(), t.name(), t.goal().name(), t.daysPerWeek()))
                .toList();
    }
}