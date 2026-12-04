package com.fitmate.admin.infrastructure.persistence;

import com.fitmate.admin.domain.TemplateBrief;
import com.fitmate.admin.domain.TemplateGateway;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * 模板状态读写实现。
 *
 * <p>这是审核模块里唯一直接碰 `t_template` 的地方 —— 端口在 domain，SQL 在 Mapper，
 * 审核的业务代码不知道表长什么样。
 */
@Repository
public class TemplateGatewayImpl implements TemplateGateway {

    private final TemplateReviewMapper mapper;

    public TemplateGatewayImpl(TemplateReviewMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Optional<TemplateBrief> find(Long templateId) {
        TemplateBriefView v = mapper.findBrief(templateId);
        if (v == null) {
            return Optional.empty();
        }
        return Optional.of(toBrief(v));
    }

    private TemplateBrief toBrief(TemplateBriefView v) {
        return new TemplateBrief(v.getId(), v.getOwnerId(), v.getStatus(),
                v.getVersion() == null ? 0 : v.getVersion(), v.getName(), v.getGoal(),
                v.getDaysPerWeek() == null ? 0 : v.getDaysPerWeek());
    }

    @Override
    public java.util.List<TemplateBrief> listByOwner(Long ownerId) {
        return mapper.listByOwner(ownerId).stream().map(this::toBrief).toList();
    }

    @Override
    public void markPending(Long templateId, Long auditTaskId) {
        mapper.markPending(templateId, auditTaskId);
    }

    @Override
    public void applyDecision(Long templateId, boolean approved) {
        if (approved) {
            mapper.publish(templateId);
        } else {
            mapper.reject(templateId);
        }
    }

    @Override
    public void bumpVersion(Long templateId) {
        mapper.bumpVersion(templateId);
    }

    @Override
    public boolean offline(Long templateId) {
        return mapper.offline(templateId) > 0;
    }
}