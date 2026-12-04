package com.fitmate.admin.infrastructure.persistence;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fitmate.admin.domain.AuditStatus;
import com.fitmate.admin.domain.AuditTargetType;
import com.fitmate.admin.domain.AuditTask;
import com.fitmate.admin.domain.AuditTaskRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 审核工单仓储实现。
 */
@Repository
public class AuditTaskRepositoryImpl implements AuditTaskRepository {

    private final AuditTaskMapper mapper;

    public AuditTaskRepositoryImpl(AuditTaskMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Optional<AuditTask> findById(Long id) {
        return Optional.ofNullable(mapper.selectById(id)).map(this::toDomain);
    }

    @Override
    public List<AuditTask> listByStatus(AuditStatus status, int limit) {
        return mapper.selectList(Wrappers.<AuditTaskDO>lambdaQuery()
                        .eq(AuditTaskDO::getStatus, status.name())
                        .orderByAsc(AuditTaskDO::getSubmittedAt)
                        .last("LIMIT " + limit))
                .stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public Optional<AuditTask> findPendingByTarget(AuditTargetType type, Long targetId) {
        AuditTaskDO d = mapper.selectOne(Wrappers.<AuditTaskDO>lambdaQuery()
                .eq(AuditTaskDO::getTargetType, type.name())
                .eq(AuditTaskDO::getTargetId, targetId)
                .eq(AuditTaskDO::getStatus, AuditStatus.PENDING.name())
                .last("LIMIT 1"));
        return Optional.ofNullable(d).map(this::toDomain);
    }

    @Override
    public AuditTask create(AuditTask task) {
        AuditTaskDO d = new AuditTaskDO();
        d.setTargetType(task.targetType().name());
        d.setTargetId(task.targetId());
        d.setStatus(AuditStatus.PENDING.name());
        d.setSubmittedAt(task.submittedAt());
        d.setVersion(0);
        mapper.insert(d);
        return new AuditTask(d.getId(), AuditTargetType.of(d.getTargetType()), d.getTargetId(),
                AuditStatus.of(d.getStatus()), d.getReviewerId(), d.getComment(),
                d.getSubmittedAt(), d.getDecidedAt());
    }

    @Override
    public int decide(Long id, AuditStatus status, Long reviewerId, String comment,
                      LocalDateTime decidedAt) {
        return mapper.decide(id, status.name(), reviewerId, comment, decidedAt);
    }

    private AuditTask toDomain(AuditTaskDO d) {
        return new AuditTask(d.getId(), AuditTargetType.of(d.getTargetType()), d.getTargetId(),
                AuditStatus.of(d.getStatus()), d.getReviewerId(), d.getComment(),
                d.getSubmittedAt(), d.getDecidedAt());
    }
}