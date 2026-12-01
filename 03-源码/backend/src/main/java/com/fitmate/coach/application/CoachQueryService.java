package com.fitmate.coach.application;

import com.fitmate.coach.application.dto.CoachMemberVO;
import com.fitmate.coach.application.dto.MemberSummaryVO;
import com.fitmate.coach.domain.AuthorizationScope;
import com.fitmate.coach.domain.CoachMemberQueryRepository;
import com.fitmate.coach.domain.CoachMemberRow;
import com.fitmate.stats.application.StatsQueryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * 教练视角的查询：我的学员、学员训练摘要。
 *
 * <p>**每次查询都实时校验授权**（`requireScope`），不缓存：
 * 用户收回授权后必须立刻生效，缓存会让"已收回"存在几十秒的窗口期。
 * 代价是每个请求多一次索引查询，这个量级完全可以接受。
 */
@Service
public class CoachQueryService {

    /** "近 7 天"含今天，共 7 个自然日。 */
    private static final int RECENT_DAYS = 7;

    private final CoachMemberQueryRepository memberQueryRepository;
    private final AuthorizationService authorizationService;
    private final StatsQueryService statsQueryService;

    public CoachQueryService(CoachMemberQueryRepository memberQueryRepository,
                             AuthorizationService authorizationService,
                             StatsQueryService statsQueryService) {
        this.memberQueryRepository = memberQueryRepository;
        this.authorizationService = authorizationService;
        this.statsQueryService = statsQueryService;
    }

    @Transactional(readOnly = true)
    public List<CoachMemberVO> listMembers(Long coachId) {
        LocalDate from = LocalDate.now().minusDays(RECENT_DAYS - 1L);
        return memberQueryRepository.listMembers(coachId, from).stream()
                .map(CoachQueryService::toVO)
                .toList();
    }

    /**
     * 单个学员的近 7 天摘要。
     *
     * <p>SUMMARY 授权只返回总量（容量/组数/天数），points 为 null；
     * DETAIL 才返回逐日明细。这样"授权范围"不只是个字段，而是真的改变了返回内容。
     */
    @Transactional(readOnly = true)
    public MemberSummaryVO summary(Long coachId, Long memberId) {
        AuthorizationScope scope = authorizationService.requireScope(coachId, memberId);

        LocalDate to = LocalDate.now();
        LocalDate from = to.minusDays(RECENT_DAYS - 1L);
        StatsQueryService.TonnageSeries series = statsQueryService.tonnage(memberId, from, to);

        return new MemberSummaryVO(memberId, scope.name(), from, to, series.total(),
                series.totalSets(), series.points().size(),
                scope == AuthorizationScope.DETAIL ? series.points() : null);
    }

    private static CoachMemberVO toVO(CoachMemberRow row) {
        return new CoachMemberVO(row.memberId(), row.nickname(), row.scope(), row.expireAt(),
                row.lastTrainDate(), row.tonnage7d());
    }
}