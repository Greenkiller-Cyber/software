package com.fitmate.coach.infrastructure.persistence;

import com.fitmate.coach.domain.CoachComment;
import com.fitmate.coach.domain.CoachCommentRepository;
import com.fitmate.coach.domain.CoachCommentView;
import com.fitmate.coach.domain.CommentTarget;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 点评仓储实现。
 */
@Repository
public class CoachCommentRepositoryImpl implements CoachCommentRepository {

    private final CoachCommentMapper mapper;

    public CoachCommentRepositoryImpl(CoachCommentMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public CoachComment save(CoachComment comment) {
        CoachCommentDO row = new CoachCommentDO();
        row.setCoachId(comment.coachId());
        row.setMemberId(comment.memberId());
        row.setTargetType(comment.targetType().name());
        row.setTargetId(comment.targetId());
        row.setRating(comment.rating());
        row.setContent(comment.content());
        mapper.insert(row);
        // createdAt 由数据库默认值填充：MQ/重试场景下"应用时钟"和"库时钟"可能不一致，
        // 列表按时间排序要统一口径，所以以库为准
        CoachCommentDO saved = mapper.selectById(row.getId());
        return new CoachComment(saved.getId(), saved.getCoachId(), saved.getMemberId(),
                CommentTarget.of(saved.getTargetType()), saved.getTargetId(),
                saved.getRating(), saved.getContent(), saved.getCreatedAt());
    }

    @Override
    public boolean exists(Long coachId, CommentTarget targetType, Long targetId) {
        return mapper.countByCoachAndTarget(coachId, targetType.name(), targetId) > 0;
    }

    @Override
    public List<CoachCommentView> listByMember(Long memberId, int limit) {
        return mapper.listByMember(memberId, limit).stream().map(CoachCommentRepositoryImpl::toView).toList();
    }

    @Override
    public List<CoachCommentView> listByCoachAndMember(Long coachId, Long memberId, int limit) {
        return mapper.listByCoachAndMember(coachId, memberId, limit).stream()
                .map(CoachCommentRepositoryImpl::toView).toList();
    }

    private static CoachCommentView toView(CoachCommentRow row) {
        return new CoachCommentView(row.getId(), row.getCoachId(), row.getCoachName(),
                row.getMemberId(), row.getMemberName(), CommentTarget.of(row.getTargetType()),
                row.getTargetId(), row.getRating(), row.getContent(), row.getCreatedAt());
    }
}