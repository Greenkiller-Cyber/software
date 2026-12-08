package com.fitmate.coach.domain;

/**
 * "这个教练能不能动这个学员"的端口。
 *
 * <p>为什么不直接依赖 {@code AuthorizationService}：那是 application 层的类，
 * domain 不能反向依赖 application（R-04）。端口放在 domain，实现放在 application，
 * 依赖方向就还是"由外向里"。
 *
 * <p>注意语义是**授权**而不是“能看”：写点评要求存在生效中的授权，
 * SUMMARY 与 DETAIL 都允许 —— 点评给的是建议，不涉及读取逐日明细。
 */
public interface MemberAccessPort {

    /**
     * 无权时抛 403（不区分"学员不存在"，避免教练探测用户是否存在）。
     */
    void requireAuthorized(Long coachId, Long memberId);
}