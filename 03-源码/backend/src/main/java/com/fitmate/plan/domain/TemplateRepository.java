package com.fitmate.plan.domain;

import java.util.List;
import java.util.Optional;

/**
 * 模板仓储端口（只读：模板的创建与审核属于教练/管理端，第 11 周实现）。
 */
public interface TemplateRepository {

    /** 按目标找最新的已发布模板 */
    Optional<Template> findPublishedByGoal(TrainingGoal goal);

    List<Template> listPublished();

    List<TemplateItem> findItems(Long templateId);
}