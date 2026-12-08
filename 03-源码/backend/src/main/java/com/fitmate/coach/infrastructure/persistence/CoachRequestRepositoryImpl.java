package com.fitmate.coach.infrastructure.persistence;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fitmate.coach.domain.CoachRequest;
import com.fitmate.coach.domain.CoachRequestRepository;
import com.fitmate.coach.domain.RequestStatus;
import com.fitmate.coach.domain.RequestType;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 申请仓储实现。
 */
@Repository
public class CoachRequestRepositoryImpl implements CoachRequestRepository {

    private final CoachRequestMapper mapper;

    public CoachRequestRepositoryImpl(CoachRequestMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public CoachRequest insert(CoachRequest request) {
        CoachRequestDO row = new CoachRequestDO();
        row.setMemberId(request.memberId());
        row.setCoachId(request.coachId());
        row.setType(request.type().name());
        row.setTitle(request.title());
        row.setContent(request.content());
        row.setPreferredDate(request.preferredDate());
        row.setStatus(RequestStatus.PENDING.name());
        row.setReply(null);
        row.setCreatedAt(null);
        mapper.insert(row);
        return findById(row.getId()).orElseThrow();
    }

    @Override
    public Optional<CoachRequest> findById(Long id) {
        return Optional.ofNullable(mapper.selectById(id)).map(this::toDomain);
    }

    @Override
    public int updateStatus(CoachRequest request, RequestStatus expected) {
        return mapper.updateStatus(request.id(), expected.name(), request.status().name(),
                request.reply(), request.decidedAt(), request.finishedAt());
    }

    @Override
    public List<CoachRequest> listByMember(Long memberId, int limit) {
        return mapper.selectList(Wrappers.<CoachRequestDO>lambdaQuery()
                        .eq(CoachRequestDO::getMemberId, memberId)
                        .orderByDesc(CoachRequestDO::getCreatedAt)
                        .last("LIMIT " + Math.max(1, limit)))
                .stream().map(this::toDomain).toList();
    }

    @Override
    public List<CoachRequest> listByCoach(Long coachId, int limit) {
        return mapper.selectList(Wrappers.<CoachRequestDO>lambdaQuery()
                        .eq(CoachRequestDO::getCoachId, coachId)
                        .orderByDesc(CoachRequestDO::getCreatedAt)
                        .last("LIMIT " + Math.max(1, limit)))
                .stream().map(this::toDomain).toList();
    }

    @Override
    public int countPending(Long memberId) {
        return mapper.countPending(memberId);
    }

    /** 学员是否已授权该教练（授权是发起申请的前提）。 */
    public boolean hasAuthorization(Long memberId, Long coachId) {
        return mapper.countActiveAuthorization(memberId, coachId) > 0;
    }

    private CoachRequest toDomain(CoachRequestDO row) {
        return new CoachRequest(row.getId(), row.getMemberId(), row.getCoachId(),
                RequestType.valueOf(row.getType()), row.getTitle(), row.getContent(),
                row.getPreferredDate(), RequestStatus.valueOf(row.getStatus()), row.getReply(),
                row.getDecidedAt(), row.getFinishedAt(), row.getCreatedAt());
    }
}