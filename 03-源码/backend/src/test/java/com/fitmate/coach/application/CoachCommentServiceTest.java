package com.fitmate.coach.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.fitmate.coach.domain.Coach;
import com.fitmate.coach.domain.CoachComment;
import com.fitmate.coach.domain.CoachCommentRepository;
import com.fitmate.coach.domain.CoachCommentView;
import com.fitmate.coach.domain.CoachOption;
import com.fitmate.coach.domain.CoachRepository;
import com.fitmate.coach.domain.CommentAddedEvent;
import com.fitmate.coach.domain.CommentTarget;
import com.fitmate.coach.domain.CommentTargetGateway;
import com.fitmate.coach.domain.MemberAccessPort;
import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import com.fitmate.common.outbox.OutboxMessage;
import com.fitmate.common.outbox.OutboxRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 点评的规则边界：授权、归属、唯一、内容与评分。
 *
 * <p>这一组用例的核心是"四种拒绝"—— 403 没授权 / 404 不是他的对象 / 409 评过 / 400 内容不合法。
 * 正常路径只有一条，拒绝路径有四条，所以测试重心在拒绝。
 */
class CoachCommentServiceTest {

    private static final Long COACH = 2L;
    private static final Long MEMBER = 1L;

    private FakeCommentRepository commentRepository;
    private FakeTargetGateway targetGateway;
    private FakeAccessPort accessPort;
    private FakeOutbox outbox;
    private CoachCommentService service;

    @BeforeEach
    void setUp() {
        commentRepository = new FakeCommentRepository();
        targetGateway = new FakeTargetGateway();
        accessPort = new FakeAccessPort();
        outbox = new FakeOutbox();
        service = new CoachCommentService(commentRepository, targetGateway, accessPort,
                new FakeCoachRepository(), outbox,
                new ObjectMapper().registerModule(new JavaTimeModule()));
    }

    private String text() {
        return "深蹲离心阶段太快了，建议下放用 3 秒，膝盖别内扣。";
    }

    @Test
    @DisplayName("已授权 + 对象属于该学员：点评落库并发一条 notify.coach.comment")
    void writesCommentAndPublishes() {
        CoachComment saved = service.comment(COACH, MEMBER, "SESSION", 21L, 4, text());

        assertEquals(1, commentRepository.saved.size());
        assertEquals(CommentTarget.SESSION, saved.targetType());
        assertEquals(1, outbox.messages.size());
        OutboxMessage message = outbox.messages.get(0);
        assertEquals("notify.coach.comment", message.eventType());
        assertTrue(message.payload().contains("\"coachName\":\"李强\""));
        assertTrue(message.payload().contains("\"eventId\":\"COMMENT:1:v1\""));
    }

    @Test
    @DisplayName("未授权：403，且先于归属校验（不泄露对象是否存在）")
    void rejectsWhenNotAuthorized() {
        accessPort.authorized = false;

        BizException e = assertThrows(BizException.class,
                () -> service.comment(COACH, MEMBER, "SESSION", 21L, 5, text()));

        assertEquals(ErrorCode.FORBIDDEN, e.getErrorCode());
        assertEquals(0, targetGateway.calls, "未授权时不应再查对象归属");
        assertTrue(commentRepository.saved.isEmpty());
    }

    @Test
    @DisplayName("对象不属于该学员：404（可猜 ID 也不能评别人的训练）")
    void rejectsForeignTarget() {
        targetGateway.owned = false;

        BizException e = assertThrows(BizException.class,
                () -> service.comment(COACH, MEMBER, "SESSION", 999L, 5, text()));

        assertEquals(ErrorCode.NOT_FOUND, e.getErrorCode());
        assertTrue(commentRepository.saved.isEmpty());
    }

    @Test
    @DisplayName("同一对象重复点评：409")
    void rejectsDuplicate() {
        service.comment(COACH, MEMBER, "PLAN", 3L, 4, text());

        BizException e = assertThrows(BizException.class,
                () -> service.comment(COACH, MEMBER, "PLAN", 3L, 5, text()));

        assertEquals(ErrorCode.CONFLICT, e.getErrorCode());
        assertEquals(1, commentRepository.saved.size());
    }

    @Test
    @DisplayName("不同对象可以分别点评（唯一键是 coach+target，不是 coach+member）")
    void allowsDifferentTargets() {
        service.comment(COACH, MEMBER, "PLAN", 3L, 4, text());
        service.comment(COACH, MEMBER, "SESSION", 21L, 4, text());

        assertEquals(2, commentRepository.saved.size());
    }

    @Test
    @DisplayName("内容太短：400（“加油”这种话没有信息量）")
    void rejectsShortContent() {
        BizException e = assertThrows(BizException.class,
                () -> service.comment(COACH, MEMBER, "SESSION", 21L, 5, "加油"));

        assertEquals(ErrorCode.PARAM_INVALID, e.getErrorCode());
    }

    @Test
    @DisplayName("内容超 500 字：400")
    void rejectsLongContent() {
        String tooLong = "练".repeat(501);

        BizException e = assertThrows(BizException.class,
                () -> service.comment(COACH, MEMBER, "SESSION", 21L, 5, tooLong));

        assertEquals(ErrorCode.PARAM_INVALID, e.getErrorCode());
    }

    @Test
    @DisplayName("评分越界：400；评分为空允许（只想说两句）")
    void validatesRating() {
        assertThrows(BizException.class,
                () -> service.comment(COACH, MEMBER, "SESSION", 21L, 6, text()));

        CoachComment noRating = service.comment(COACH, MEMBER, "SESSION", 22L, null, text());
        assertEquals(null, noRating.rating());
    }

    @Test
    @DisplayName("对象类型非法：400")
    void rejectsUnknownTargetType() {
        BizException e = assertThrows(BizException.class,
                () -> service.comment(COACH, MEMBER, "GOAL", 1L, 5, text()));

        assertEquals(ErrorCode.PARAM_INVALID, e.getErrorCode());
    }

    @Test
    @DisplayName("教练查自己的点评：未授权 403；授权后按时间倒序返回")
    void listForCoachRequiresAuthorization() {
        accessPort.authorized = false;
        assertThrows(BizException.class, () -> service.listForCoach(COACH, MEMBER));

        accessPort.authorized = true;
        commentRepository.views.add(new CoachCommentView(1L, COACH, "李强", MEMBER, "张伟",
                CommentTarget.SESSION, 21L, 5, text(), LocalDateTime.now()));
        assertEquals(1, service.listForCoach(COACH, MEMBER).size());
    }

    @Test
    @DisplayName("学员看收到的点评：不需要授权，按人查")
    void memberListsReceived() {
        commentRepository.views.add(new CoachCommentView(2L, COACH, "李强", MEMBER, "张伟",
                CommentTarget.PLAN, 3L, 4, text(), LocalDateTime.now()));

        List<CoachCommentView> mine = service.listMine(MEMBER);

        assertEquals(1, mine.size());
        assertEquals("李强", mine.get(0).coachName());
    }

    @Test
    @DisplayName("摘要按字符截断，不切坏中文，且带省略号")
    void excerptCutsByCharacters() {
        CoachComment shortOne = new CoachComment(1L, COACH, MEMBER, CommentTarget.SESSION, 21L, 5,
                "短内容", LocalDateTime.now());
        CoachComment longOne = new CoachComment(2L, COACH, MEMBER, CommentTarget.SESSION, 21L, 5,
                "深蹲".repeat(40), LocalDateTime.now());

        assertEquals("短内容", shortOne.excerpt(10));
        String cut = longOne.excerpt(5);
        assertEquals(6, cut.length(), "5 个字符 + 1 个省略号");
        assertTrue(cut.endsWith("…"));
    }

    @Test
    @DisplayName("VO 映射带对象类型中文名，前端不必再维护枚举映射")
    void mapsToVoWithChineseLabel() {
        CoachComment comment = new CoachComment(7L, COACH, MEMBER, CommentTarget.PLAN, 2L, 5,
                text(), LocalDateTime.now());

        var vo = com.fitmate.coach.application.dto.CoachCommentVO.of(comment);

        assertEquals("PLAN", vo.targetType());
        assertEquals("计划", vo.targetLabel());
        assertEquals(2L, vo.targetId());
        assertEquals(5, vo.rating());
    }

    // ---------------- 假实现 ----------------

    private static class FakeCommentRepository implements CoachCommentRepository {

        private final List<CoachComment> saved = new ArrayList<>();
        private final List<CoachCommentView> views = new ArrayList<>();

        @Override
        public CoachComment save(CoachComment comment) {
            CoachComment persisted = new CoachComment((long) saved.size() + 1, comment.coachId(),
                    comment.memberId(), comment.targetType(), comment.targetId(), comment.rating(),
                    comment.content(), LocalDateTime.now());
            saved.add(persisted);
            return persisted;
        }

        @Override
        public boolean exists(Long coachId, CommentTarget targetType, Long targetId) {
            return saved.stream().anyMatch(c -> c.coachId().equals(coachId)
                    && c.targetType() == targetType && c.targetId().equals(targetId));
        }

        @Override
        public List<CoachCommentView> listByMember(Long memberId, int limit) {
            return views.stream().filter(v -> v.memberId().equals(memberId)).toList();
        }

        @Override
        public List<CoachCommentView> listByCoachAndMember(Long coachId, Long memberId, int limit) {
            return views.stream().filter(v -> v.coachId().equals(coachId)
                    && v.memberId().equals(memberId)).toList();
        }
    }

    private static class FakeTargetGateway implements CommentTargetGateway {

        private boolean owned = true;
        private int calls = 0;

        @Override
        public boolean belongsTo(Long memberId, CommentTarget targetType, Long targetId) {
            calls++;
            return owned;
        }
    }

    private static class FakeAccessPort implements MemberAccessPort {

        private boolean authorized = true;

        @Override
        public void requireAuthorized(Long coachId, Long memberId) {
            if (!authorized) {
                throw new BizException(ErrorCode.FORBIDDEN, "未获得该会员的数据查看授权");
            }
        }
    }

    private static class FakeCoachRepository implements CoachRepository {

        @Override
        public Optional<Coach> findById(Long coachId) {
            return Optional.of(new Coach(coachId, "李强", "ACTIVE"));
        }

        @Override
        public List<CoachOption> listActive() {
            return List.of();
        }
    }

    private static class FakeOutbox implements OutboxRepository {

        private final List<OutboxMessage> messages = new ArrayList<>();

        @Override
        public void save(OutboxMessage message) {
            messages.add(message);
        }

        @Override
        public List<OutboxMessage> findPending(int limit) {
            return List.of();
        }

        @Override
        public void markSent(Long id) {
        }

        @Override
        public void markFailed(Long id, String reason) {
        }
    }
}
