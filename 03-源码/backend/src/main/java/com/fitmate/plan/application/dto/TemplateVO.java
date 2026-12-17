package com.fitmate.plan.application.dto;

import com.fitmate.plan.domain.Template;
import com.fitmate.plan.domain.TrainingGoal;

import java.util.List;

/**
 * 模板视图。
 *
 * <p>会员选模板时最关心的四件事：谁出的（可信度）、练几天（能不能坚持）、
 * 适合什么目标、一句话简介。只给 id 和名字等于让人盲选。
 */
public record TemplateVO(
        Long id,
        String name,
        String description,
        String goal,
        String goalLabel,
        int daysPerWeek,
        Long ownerId,
        String ownerName,
        String status,
        int itemCount,
        int version,
        /** 当前状态下能否提交审核：DRAFT / REJECTED 可以。由后端算，前端不再维护第二套状态规则 */
        boolean submittable
) {

    public static TemplateVO of(Template t, String ownerName, int itemCount) {
        return new TemplateVO(t.id(), t.name(), t.description(), t.goal().name(),
                labelOf(t.goal()), t.daysPerWeek(), t.ownerId(), ownerName, t.status(), itemCount,
                t.version(), t.isEditableStatus());
    }

    public static List<TemplateVO> of(List<Template> templates, java.util.function.Function<Long, String> nicknames,
                                      java.util.function.Function<Long, Integer> itemCounts) {
        return templates.stream()
                .map(t -> of(t, nicknames.apply(t.ownerId()), itemCounts.apply(t.id())))
                .toList();
    }

    public static String labelOf(TrainingGoal goal) {
        return switch (goal) {
            case HYPERTROPHY -> "增肌";
            case FAT_LOSS -> "减脂";
            case TONE -> "塑形";
            case STRENGTH -> "力量";
        };
    }
}