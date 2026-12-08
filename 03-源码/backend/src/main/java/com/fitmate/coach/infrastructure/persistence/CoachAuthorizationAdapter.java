package com.fitmate.coach.infrastructure.persistence;

import com.fitmate.coach.application.CoachAuthorizationLookup;
import org.springframework.stereotype.Component;

/**
 * 授权查询的适配器：把 Mapper 的计数查询包装成应用层端口。
 */
@Component
public class CoachAuthorizationAdapter implements CoachAuthorizationLookup {

    private final CoachRequestMapper mapper;

    public CoachAuthorizationAdapter(CoachRequestMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public boolean hasAuthorization(Long memberId, Long coachId) {
        return mapper.countActiveAuthorization(memberId, coachId) > 0;
    }
}