package com.fitmate.plan.domain;

import java.util.List;
import java.util.Optional;

/**
 * 模板仓储端口。
 *
 * <p>读侧：会员选模板（已发布的）、教练看自己的（含草稿）。
 * 写侧：教练建草稿 / 改草稿 / 删草稿；审核通过后由管理端改状态。
 */
public interface TemplateRepository {

    /** 按目标找最新的已发布模板（会员没选模板时的兜底） */
    Optional<Template> findPublishedByGoal(TrainingGoal goal);

    List<Template> listPublished();

    List<TemplateItem> findItems(Long templateId);

    Optional<Template> findById(Long templateId);

    /** 某教练创建的全部模板（含草稿 / 待审 / 已上架） */
    List<Template> listByOwner(Long ownerId);

    /** 新建模板（状态由调用方给，通常是 DRAFT），返回带主键的实例 */
    Template create(Template template);

    /** 只更新元信息（名称 / 简介 / 每周天数），不动状态与版本 */
    void updateMeta(Long templateId, String name, String description, int daysPerWeek);

    /** 用新清单整体替换动作项（先删后插，避免逐条 diff） */
    void replaceItems(Long templateId, List<TemplateItem> items);

    /** 逻辑删除（deleted=1）。已上架的模板应先下架再删。 */
    void softDelete(Long templateId);
}