package com.fitmate.admin.domain;

import java.util.Optional;

/**
 * 模板状态读写端口。
 *
 * <p>审核模块要改 `t_template.status`，但模板的业务归属在 exercise 模块。
 * 这里用端口而不是直接依赖 exercise 的 Service：**审核只关心两个动作**（提交、决定），
 * 不需要知道模板怎么渲染、怎么被计划引用。将来模板换成别的东西，只换这个端口的实现。
 */
public interface TemplateGateway {

    Optional<TemplateBrief> find(Long templateId);

    /**
     * 某人的模板列表。
     *
     * @param ownerId 创建者；传 null 表示不限（管理员看全部）
     */
    java.util.List<TemplateBrief> listByOwner(Long ownerId);

    /** 提交审核：状态置 PENDING，并挂上工单号。 */
    void markPending(Long templateId, Long auditTaskId);

    /**
     * 执行审核结果。
     *
     * @param approved true = 上架（PUBLISHED）；false = 驳回（REJECTED）
     */
    void applyDecision(Long templateId, boolean approved);

    /** 版本号 +1（驳回后重提用，模板内容已改，旧审核结论失效）。 */
    void bumpVersion(Long templateId);

    /**
     * 下架：把 `PUBLISHED` 改成 `OFFLINE`。
     *
     * @return 是否真的改了一行（已经不是 PUBLISHED 时为 false，调用方据此返回 409）
     */
    boolean offline(Long templateId);
}