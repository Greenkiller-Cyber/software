package com.fitmate.coach.application;

import com.fitmate.coach.domain.AuthorizationQueryRepository;
import com.fitmate.coach.domain.AuthorizationScope;
import com.fitmate.coach.domain.AuthorizationStatus;
import com.fitmate.coach.domain.Coach;
import com.fitmate.coach.domain.CoachAuthorization;
import com.fitmate.coach.domain.CoachAuthorizationRepository;
import com.fitmate.coach.domain.CoachOption;
import com.fitmate.coach.domain.CoachRepository;
import com.fitmate.coach.domain.MemberAuthorizationView;
import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 授权关系的写路径：授予、收回、校验；以及会员视角的授权列表。
 *
 * <p>这是 C1（多角色权限）的核心。三条规则：
 * <ol>
 *   <li><b>授权只能由学员发起</b>：教练不能给自己拉学员，也不能互相授权。</li>
 *   <li><b>过期靠时间判断</b>，不靠定时任务改状态。定时任务只负责把状态刷成 EXPIRED 以便看板，
 *       判定时一律 `now < expireAt`。</li>
 *   <li><b>过期但状态仍为 ACTIVE 的行会占住唯一索引</b>：再次授权时先回收旧行再插入，
 *       否则会撞 `uk_active_pair` 变成 500。</li>
 * </ol>
 */
@Service
public class AuthorizationService {

    /** 默认有效期 90 天：足够一个训练周期，也不至于"一次授权终身可见"。 */
    static final int DEFAULT_VALID_DAYS = 90;

    /** 上限 365 天：防止误传超大值导致授权近似永久。 */
    static final int MAX_VALID_DAYS = 365;

    private final CoachAuthorizationRepository authorizationRepository;
    private final AuthorizationQueryRepository authorizationQueryRepository;
    private final CoachRepository coachRepository;

    public AuthorizationService(CoachAuthorizationRepository authorizationRepository,
                                AuthorizationQueryRepository authorizationQueryRepository,
                                CoachRepository coachRepository) {
        this.authorizationRepository = authorizationRepository;
        this.authorizationQueryRepository = authorizationQueryRepository;
        this.coachRepository = coachRepository;
    }

    /**
     * 学员授权给教练。
     *
     * @param validDays 有效天数，null 取默认 90；范围 1–365
     */
    @Transactional
    public CoachAuthorization grant(Long memberId, Long coachId, AuthorizationScope scope,
                                    Integer validDays) {
        if (coachId == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "教练 ID 不能为空");
        }
        if (coachId.equals(memberId)) {
            throw new BizException(ErrorCode.FORBIDDEN, "不能给自己授权");
        }

        Coach coach = coachRepository.findById(coachId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "教练不存在"));
        if (!coach.isActive()) {
            // 不区分"未审核"与"已驳回"对外提示，只告诉用户当前不可授权
            throw new BizException(ErrorCode.CONFLICT, "该教练资质未通过审核，暂不能授权");
        }

        LocalDateTime now = LocalDateTime.now();
        authorizationRepository.findActivePair(memberId, coachId).ifPresent(existing -> {
            if (existing.isValidAt(now)) {
                throw new BizException(ErrorCode.CONFLICT,
                        "已存在生效中的授权（至 " + existing.expireAt().toLocalDate() + "），请先收回");
            }
            // 过期但仍占着唯一索引：先回收，否则插入会撞 uk_active_pair
            authorizationRepository.revoke(existing.id());
        });

        int days = validDays == null ? DEFAULT_VALID_DAYS : validDays;
        if (days < 1 || days > MAX_VALID_DAYS) {
            throw new BizException(ErrorCode.PARAM_INVALID, "有效期需在 1–365 天之间");
        }

        CoachAuthorization authorization = new CoachAuthorization(null, memberId, coachId,
                scope == null ? AuthorizationScope.SUMMARY : scope,
                now.plusDays(days), AuthorizationStatus.ACTIVE, null);
        return authorizationRepository.save(authorization);
    }

    /**
     * 学员收回授权。收回后教练立即看不到数据（判定不看缓存，每次查库）。
     */
    @Transactional
    public void revoke(Long memberId, Long coachId) {
        CoachAuthorization existing = authorizationRepository.findActivePair(memberId, coachId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "没有可收回的授权"));
        authorizationRepository.revoke(existing.id());
    }

    /**
     * 会员看到的授权列表：包含已收回与已过期，`valid` 由服务端算好。
     *
     * <p>为什么保留历史行：会员需要知道"我曾授权给谁、什么时候收回的"，
     * 只显示生效中的会让人以为记录丢了。
     */
    @Transactional(readOnly = true)
    public List<MemberAuthorizationView> listMine(Long memberId) {
        return authorizationQueryRepository.listByMember(memberId);
    }

    /**
     * 可授权的教练列表（只含已通过资质审核的）。
     */
    @Transactional(readOnly = true)
    public List<CoachOption> availableCoaches() {
        return coachRepository.listActive();
    }

    /**
     * 校验"该教练当前是否有权查看该学员"，返回可见范围。
     *
     * <p>不返回 404 而是统一 403：让教练无法通过状态码判断"这个学员存在但没授权我"。
     */
    @Transactional(readOnly = true)
    public AuthorizationScope requireScope(Long coachId, Long memberId) {
        LocalDateTime now = LocalDateTime.now();
        return authorizationRepository.findActivePair(memberId, coachId)
                .filter(a -> a.isValidAt(now))
                .map(CoachAuthorization::scope)
                .orElseThrow(() -> new BizException(ErrorCode.FORBIDDEN,
                        "未获得该会员的数据查看授权"));
    }
}