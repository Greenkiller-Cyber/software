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
 * 模板仓储实现。
 *
 * <p>写侧只做"落库"，不做权限与状态判断 —— 那些属于 application 层，
 * 否则同一套规则会在 controller / service / repository 三处各写一遍。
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

    @Override
    public Optional<Template> findById(Long templateId) {
        return Optional.ofNullable(templateMapper.selectById(templateId)).map(this::toDomain);
    }

    @Override
    public List<Template> listByOwner(Long ownerId) {
        return templateMapper.selectList(Wrappers.<TemplateDO>lambdaQuery()
                        .eq(TemplateDO::getOwnerId, ownerId)
                        .orderByDesc(TemplateDO::getUpdatedAt))
                .stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public Template create(Template template) {
        TemplateDO d = new TemplateDO();
        d.setOwnerId(template.ownerId());
        d.setName(template.name());
        d.setDescription(template.description());
        d.setGoal(template.goal().name());
        d.setDaysPerWeek(template.daysPerWeek());
        d.setStatus(template.status());
        d.setVersion(1);
        templateMapper.insert(d);
        return new Template(d.getId(), d.getOwnerId(), d.getName(), d.getDescription(),
                template.goal(), template.daysPerWeek(), d.getStatus(), 1);
    }

    @Override
    public void updateMeta(Long templateId, String name, String description, int daysPerWeek) {
        TemplateDO d = new TemplateDO();
        d.setId(templateId);
        d.setName(name);
        d.setDescription(description);
        d.setDaysPerWeek(daysPerWeek);
        templateMapper.updateById(d);
    }

    @Override
    public void replaceItems(Long templateId, List<TemplateItem> items) {
        templateItemMapper.deleteByTemplateId(templateId);
        for (TemplateItem item : items) {
            templateItemMapper.insertOne(templateId, item.dayIndex(), item.orderNo(),
                    item.exerciseId(), item.sets(), item.reps(), item.restSec());
        }
    }

    @Override
    public void softDelete(Long templateId) {
        templateMapper.deleteById(templateId);
    }

    private Template toDomain(TemplateDO d) {
        return new Template(d.getId(), d.getOwnerId(), d.getName(), d.getDescription(),
                TrainingGoal.of(d.getGoal()), d.getDaysPerWeek() == null ? 0 : d.getDaysPerWeek(),
                d.getStatus(), d.getVersion() == null ? 1 : d.getVersion());
    }
}