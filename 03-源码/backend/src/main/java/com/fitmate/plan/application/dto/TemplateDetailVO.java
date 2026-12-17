package com.fitmate.plan.application.dto;

import com.fitmate.plan.domain.Template;
import com.fitmate.plan.domain.TemplateItem;

import java.util.List;

/**
 * 模板详情：元信息 + 完整动作清单。
 *
 * <p>为什么单独一个 VO：编辑模板必须先回填动作项，只给列表里的"12 个动作"没法改；
 * 但列表接口为每个模板都带全量动作项又会把响应撑大一倍。
 */
public record TemplateDetailVO(
        TemplateVO template,
        List<Item> items
) {

    public record Item(
            int dayIndex,
            int orderNo,
            Long exerciseId,
            String exerciseName,
            int sets,
            int reps,
            int restSec
    ) {
    }

    public static TemplateDetailVO of(Template template, String ownerName,
                                      List<TemplateItem> items) {
        List<Item> itemVOs = items.stream()
                .map(i -> new Item(i.dayIndex(), i.orderNo(), i.exerciseId(), i.exerciseName(),
                        i.sets(), i.reps(), i.restSec()))
                .toList();
        return new TemplateDetailVO(TemplateVO.of(template, ownerName, itemVOs.size()), itemVOs);
    }
}
