package com.fitmate.coach.infrastructure.persistence;

import com.fitmate.coach.domain.CommentTarget;
import com.fitmate.coach.domain.CommentTargetGateway;
import org.springframework.stereotype.Component;

/**
 * 归属校验实现：按对象类型走对应模块的表。
 *
 * <p>`coach` 不 import `execution` / `plan` 的类，只在这层用 SQL 问一句"是不是他的"。
 */
@Component
public class CommentTargetGatewayImpl implements CommentTargetGateway {

    private final CommentTargetMapper mapper;

    public CommentTargetGatewayImpl(CommentTargetMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public boolean belongsTo(Long memberId, CommentTarget targetType, Long targetId) {
        if (memberId == null || targetId == null || targetType == null) {
            return false;
        }
        return switch (targetType) {
            case SESSION -> mapper.countSessionOwned(memberId, targetId) > 0;
            case PLAN -> mapper.countPlanOwned(memberId, targetId) > 0;
        };
    }
}