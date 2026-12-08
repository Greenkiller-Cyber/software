package com.fitmate.coach.controller;

import com.fitmate.coach.application.AuthorizationService;
import com.fitmate.coach.application.CoachCommentService;
import com.fitmate.coach.application.CoachQueryService;
import com.fitmate.coach.application.dto.CoachCommentVO;
import com.fitmate.coach.application.dto.CoachMemberVO;
import com.fitmate.coach.application.dto.MemberSummaryVO;
import com.fitmate.coach.application.dto.MyAuthorizationVO;
import com.fitmate.coach.controller.dto.CoachCommentRequest;
import com.fitmate.coach.controller.dto.GrantAuthorizationRequest;
import com.fitmate.coach.domain.AuthorizationScope;
import com.fitmate.coach.domain.CoachAuthorization;
import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import com.fitmate.common.Result;
import com.fitmate.common.security.CurrentUser;
import com.fitmate.common.security.RequestContext;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 教练服务接口：授权关系 + 教练看学员。
 *
 * <p>角色边界在这里就分清：
 * <ul>
 *   <li>授予/收回授权 —— 只有 <b>MEMBER</b> 能做，教练无权自助加学员；</li>
 *   <li>看学员列表/摘要 —— 只有 <b>COACH</b> 能做，会员看不到别人的数据。</li>
 * </ul>
 * 具体"能不能看这个学员"不在这里判，而在 {@link AuthorizationService#requireScope}，
 * 因为那属于业务规则，不是路由规则。
 */
@RestController
@RequestMapping("/api/v1/coach")
public class CoachController {

    private final AuthorizationService authorizationService;
    private final CoachQueryService coachQueryService;
    private final CoachCommentService coachCommentService;

    public CoachController(AuthorizationService authorizationService,
                           CoachQueryService coachQueryService,
                           CoachCommentService coachCommentService) {
        this.authorizationService = authorizationService;
        this.coachQueryService = coachQueryService;
        this.coachCommentService = coachCommentService;
    }

    /**
     * 学员授权给教练。
     */
    @PostMapping("/authorizations")
    public Result<AuthorizationVO> grant(@Valid @RequestBody GrantAuthorizationRequest request) {
        CurrentUser user = RequestContext.current();
        requireMember(user);
        CoachAuthorization authorization = authorizationService.grant(user.userId(),
                request.coachId(), AuthorizationScope.of(request.scope()), request.validDays());
        return Result.ok(new AuthorizationVO(authorization.id(), authorization.coachId(),
                authorization.scope().name(), authorization.expireAt()));
    }

    /**
     * 学员收回授权。收回后教练立即失去访问权（判定不缓存）。
     */
    @DeleteMapping("/authorizations/{coachId}")
    public Result<Void> revoke(@PathVariable Long coachId) {
        CurrentUser user = RequestContext.current();
        requireMember(user);
        authorizationService.revoke(user.userId(), coachId);
        return Result.ok(null);
    }

    /**
     * 会员查看自己给出的授权（含已收回与已过期）。
     */
    @GetMapping("/authorizations")
    public Result<List<MyAuthorizationVO>> myAuthorizations() {
        CurrentUser user = RequestContext.current();
        requireMember(user);
        return Result.ok(authorizationService.listMine(user.userId()).stream()
                .map(MyAuthorizationVO::from)
                .toList());
    }

    /**
     * 教练的学员列表（近 7 天容量 + 最近训练日，不含逐日明细）。
     */
    @GetMapping("/members")
    public Result<List<CoachMemberVO>> members() {
        CurrentUser user = RequestContext.current();
        requireCoach(user);
        return Result.ok(coachQueryService.listMembers(user.userId()));
    }

    /**
     * 教练查看某学员近 7 天摘要。
     *
     * <p>未授权、已过期、已收回一律 403（不区分"学员不存在"与"没授权"）。
     * SUMMARY 授权下 `points` 返回 null —— 授权范围真的改变了数据内容。
     */
    @GetMapping("/members/{memberId}/summary")
    public Result<MemberSummaryVO> summary(@PathVariable Long memberId) {
        CurrentUser user = RequestContext.current();
        requireCoach(user);
        return Result.ok(coachQueryService.summary(user.userId(), memberId));
    }

    /**
     * 教练给学员的某次训练 / 某条计划写点评（FR-19）。
     *
     * <p>403 = 没授权；404 = 对象不属于该学员；409 = 这条已经评过。
     * 三个状态码分开，是因为教练在界面上要给出不同的提示。
     */
    @PostMapping("/comments")
    public Result<CoachCommentVO> comment(@Valid @RequestBody CoachCommentRequest request) {
        CurrentUser user = RequestContext.current();
        requireCoach(user);
        return Result.ok(CoachCommentVO.of(coachCommentService.comment(user.userId(),
                request.memberId(), request.targetType(), request.targetId(),
                request.rating(), request.content())));
    }

    /**
     * 教练查看自己给该学员写过的点评。
     */
    @GetMapping("/comments")
    public Result<List<CoachCommentVO>> comments(@RequestParam Long memberId) {
        CurrentUser user = RequestContext.current();
        requireCoach(user);
        return Result.ok(coachCommentService.listForCoach(user.userId(), memberId).stream()
                .map(CoachCommentVO::of)
                .toList());
    }

    /**
     * 学员查看自己收到的点评（教练姓名 + 对象类型 + 评分）。
     */
    @GetMapping("/comments/mine")
    public Result<List<CoachCommentVO>> myComments() {
        CurrentUser user = RequestContext.current();
        requireMember(user);
        return Result.ok(coachCommentService.listMine(user.userId()).stream()
                .map(CoachCommentVO::of)
                .toList());
    }

    private void requireMember(CurrentUser user) {
        if (user == null || !"MEMBER".equals(user.role())) {
            throw new BizException(ErrorCode.FORBIDDEN, "只有会员可以管理自己的教练授权");
        }
    }

    private void requireCoach(CurrentUser user) {
        if (user == null || !"COACH".equals(user.role())) {
            throw new BizException(ErrorCode.FORBIDDEN, "只有教练可以查看学员数据");
        }
    }

    /**
     * 授权结果。
     */
    public record AuthorizationVO(Long id, Long coachId, String scope, LocalDateTime expireAt) {
    }
}
