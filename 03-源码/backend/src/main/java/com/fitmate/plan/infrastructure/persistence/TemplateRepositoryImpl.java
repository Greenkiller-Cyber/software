package com.fitmate.plan.infrastructure.persistence;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fitmate.plan.domain.Template;
import com.fitmate.plan.domain.TemplateItem;
import com.fitmate.plan.domain.TemplateRepository;
import com.fitmate.plan.domain.TrainingGoal;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 模板仓储实现（只读）。
 */
@Repository
public class TemplateRepositoryImpl implements TemplateRepository {

    private static final String STATUS_PUBLISHED = "PUBLISHED";

    private final TemplateMapper templateMapper;
    private final TemplateItemMapper templateItemMapper;

    public TemplateRepositoryImpl(TemplateMapper templateMapper,
                                  TemplateItemMapper templateItemMapper) {
        this.templateMapper = templateMapper;
        this.templateItemMapper = templateItemMapper;
    }

    @Override
    public Optional<Template> findPublishedByGoal(TrainingGoal goal) {
        TemplateDO d = templateMapper.selectOne(Wrappers.<TemplateDO>lambdaQuery()
                .eq(TemplateDO::getStatus, STATUS_PUBLISHED)
                .eq(TemplateDO::getGoal, goal.name())
                .orderByDesc(TemplateDO::getPublishedAt)
                .last("LIMIT 1"));
        return Optional.ofNullable(d).map(this::toDomain);
    }

    @Override
    public List<Template> listPublished() {
        return templateMapper.selectList(Wrappers.<TemplateDO>lambdaQuery()
                        .eq(TemplateDO::getStatus, STATUS_PUBLISHED)
                        .orderByDesc(TemplateDO::getPublishedAt))
                .stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public List<TemplateItem> findItems(Long templateId) {
        return templateItemMapper.findRows(templateId).stream()
                .map(r -> new TemplateItem(r.getDayIndex(), r.getOrderNo(), r.getExerciseId(),
                        r.getExerciseName(), r.getSets(), r.getReps(), r.getRestSec()))
                .toList();
    }

    private Template toDomain(TemplateDO d) {
        return new Template(d.getId(), d.getName(), TrainingGoal.of(d.getGoal()), d.getDaysPerWeek());
    }
}