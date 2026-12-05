package com.fitmate.admin.infrastructure.persistence;

import com.fitmate.admin.domain.CoachBrief;
import com.fitmate.admin.domain.CoachGateway;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * 教练资质端口实现。
 */
@Repository
public class CoachGatewayImpl implements CoachGateway {

    private final CoachReviewMapper mapper;

    public CoachGatewayImpl(CoachReviewMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Optional<CoachBrief> find(Long coachId) {
        CoachReviewView v = mapper.findBrief(coachId);
        if (v == null) {
            return Optional.empty();
        }
        return Optional.of(new CoachBrief(v.getCoachId(), v.getRealName(), v.getStatus(),
                v.getCertifications(), v.getYears() == null ? 0 : v.getYears(),
                v.getIntro(), v.getAuditTaskId()));
    }

    @Override
    public boolean submit(Long coachId, Long auditTaskId, String certifications, int years, String intro) {
        return mapper.submit(coachId, auditTaskId, certifications, years, intro) > 0;
    }

    @Override
    public void applyDecision(Long coachId, boolean approved) {
        if (approved) {
            mapper.approve(coachId);
        } else {
            mapper.reject(coachId);
        }
    }
}