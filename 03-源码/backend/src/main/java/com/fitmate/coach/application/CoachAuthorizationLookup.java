package com.fitmate.coach.application;

/**
 * 学员是否已授权该教练。
 *
 * <p>抽成接口而不是直接注入 `CoachRequestRepositoryImpl`：应用层只该依赖接口，
 * 这也是分层校验脚本能过的前提（application 不得 import infrastructure）。
 */
public interface CoachAuthorizationLookup {

    boolean hasAuthorization(Long memberId, Long coachId);
}