package com.fitmate.coach.domain;

import java.util.List;

/**
 * 会员侧授权查询端口（带教练姓名）。
 *
 * <p>与 {@link CoachAuthorizationRepository} 分开：那个是"校验用"的端口（按 pair 查一条），
 * 这个是"展示用"的端口（列表 + 关联姓名）。校验与展示的查询形状不一样，硬塞一个接口会互相牵制。
 */
public interface AuthorizationQueryRepository {

    /** 某会员的全部授权（含已收回与已过期），按创建时间倒序。 */
    List<MemberAuthorizationView> listByMember(Long memberId);
}