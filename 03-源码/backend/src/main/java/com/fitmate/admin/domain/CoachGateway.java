package com.fitmate.admin.domain;

import java.util.Optional;

/**
 * 教练资质的读写端口。
 *
 * <p>`t_coach` 的业务归属在 coach 模块，但"提交资质"这件事属于审核流程。
 * 与 {@link TemplateGateway} 同样的取舍：审核模块只声明自己需要的三个动作，
 * 不 import coach 模块的任何 Service，避免 `admin ↔ coach` 互相依赖。
 */
public interface CoachGateway {

    Optional<CoachBrief> find(Long coachId);

    /**
     * 提交资质：写入证书/年限/简介，状态置 PENDING，挂上工单号。
     *
     * @return 是否真的改了一行（状态已不是可提交态时为 false，调用方据此返回 409）
     */
    boolean submit(Long coachId, Long auditTaskId, String certifications, int years, String intro);

    /**
     * 执行审核结果。
     *
     * @param approved true = 通过（ACTIVE）；false = 驳回（REJECTED）
     */
    void applyDecision(Long coachId, boolean approved);
}