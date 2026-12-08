package com.fitmate.coach.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitmate.coach.application.dto.CoachRequestVO;
import com.fitmate.coach.domain.CoachRequest;
import com.fitmate.coach.domain.CoachRequestRepository;
import com.fitmate.coach.domain.RequestStatus;
import com.fitmate.coach.domain.RequestType;
import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import com.fitmate.common.outbox.OutboxMessage;
import com.fitmate.common.outbox.OutboxRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 带训 / 答疑申请的状态机与越权边界（FR-20）。
 *
 * <p>这一组用例守的是四条规则：必须已授权、待处理有上限、只能动自己的、
 * 状态流转必须靠条件更新（并发下只有一个成功）。
 */
class CoachRequestServiceTest {

    private static final Long MEMBER = 1L;
    private static final Long COACH = 2L;

    private FakeRequestRepository requests;
    private FakeAuthLookup auth;
    private FakeOutbox outbox;
    private CoachRequestService service;

    @BeforeEach
    void setUp() {
        requests = new FakeRequestRepository();
        auth = new FakeAuthLookup();
        outbox = new FakeOutbox();
        service = new CoachRequestService(requests, auth, outbox, new ObjectMapper());
    }

    @Test
    @DisplayName("发起申请：落 PENDING，并写一条通知事件到 Outbox")
    void createInsertsPendingAndPublishes() {
        CoachRequestVO vo = service.create(MEMBER, COACH, RequestType.QA, "深蹲膝盖疼",
                "蹲到最低点时右膝内侧疼，需要换动作吗？", null);

        assertEquals("PENDING", vo.status());
        assertEquals("答疑", vo.typeLabel());
        assertEquals(1, outbox.saved.size(), "申请必须通知教练，否则等于没发");
        assertTrue(outbox.saved.get(0).payload().contains("\"userId\":2"), "收件人是教练");
    }

    @Test
    @DisplayName("未授权该教练：403（不能绕过学员的隐私开关）")
    void rejectsUnauthorizedCoach() {
        auth.authorized = false;

        assertEquals(ErrorCode.FORBIDDEN, assertThrows(BizException.class,
                () -> service.create(MEMBER, COACH, RequestType.QA, "问题", "内容", null)).getErrorCode());
    }

    @Test
    @DisplayName("带训必须给期望日期；日期不能早于今天")
    void validatesPreferredDate() {
        assertEquals(ErrorCode.PARAM_INVALID, assertThrows(BizException.class,
                () -> service.create(MEMBER, COACH, RequestType.TRAINING, "周末带练", "想练腿", null))
                .getErrorCode());

        assertEquals(ErrorCode.PARAM_INVALID, assertThrows(BizException.class,
                () -> service.create(MEMBER, COACH, RequestType.TRAINING, "过去", "x",
                        LocalDate.now().minusDays(1))).getErrorCode());
    }

    @Test
    @DisplayName("待处理最多 3 条：第 4 条 409（否则能把教练收件箱刷满）")
    void limitsPendingRequests() {
        for (int i = 0; i < CoachRequest.MAX_PENDING; i++) {
            service.create(MEMBER, COACH, RequestType.QA, "问题" + i, "内容" + i, null);
        }

        assertEquals(ErrorCode.CONFLICT, assertThrows(BizException.class,
                () -> service.create(MEMBER, COACH, RequestType.QA, "第 4 条", "内容", null))
                .getErrorCode());
    }

    @Test
    @DisplayName("接单：PENDING → ACCEPTED，并通知学员")
    void acceptMovesToAccepted() {
        Long id = createQa().id();

        CoachRequestVO vo = service.accept(COACH, id);

        assertEquals("ACCEPTED", vo.status());
        assertNotNull(vo.decidedAt());
        assertTrue(outbox.saved.get(outbox.saved.size() - 1).payload().contains("\"userId\":1"));
    }

    @Test
    @DisplayName("别人的申请：403（教练之间不能互相处理）")
    void rejectsForeignCoach() {
        Long id = createQa().id();
        Long otherCoach = 99L;
        auth.authorized = true;

        assertEquals(ErrorCode.FORBIDDEN, assertThrows(BizException.class,
                () -> service.accept(otherCoach, id)).getErrorCode());
    }

    @Test
    @DisplayName("重复接单：第二次 409（状态已经变了）")
    void rejectsDoubleAccept() {
        Long id = createQa().id();
        service.accept(COACH, id);

        assertEquals(ErrorCode.CONFLICT, assertThrows(BizException.class,
                () -> service.accept(COACH, id)).getErrorCode());
    }

    @Test
    @DisplayName("未接单就完成：409（必须先接单，否则学员不知道有人管了）")
    void cannotCompleteBeforeAccept() {
        Long id = createQa().id();

        assertEquals(ErrorCode.CONFLICT, assertThrows(BizException.class,
                () -> service.complete(COACH, id, "已解决")).getErrorCode());
    }

    @Test
    @DisplayName("完成必须写回复，且 ≤500 字")
    void completeRequiresReply() {
        Long id = createQa().id();
        service.accept(COACH, id);

        assertEquals(ErrorCode.PARAM_INVALID, assertThrows(BizException.class,
                () -> service.complete(COACH, id, "  ")).getErrorCode());
        assertEquals(ErrorCode.PARAM_INVALID, assertThrows(BizException.class,
                () -> service.complete(COACH, id, "回".repeat(501))).getErrorCode());

        CoachRequestVO vo = service.complete(COACH, id, "换成箱式深蹲，同时把重量降到 60kg");
        assertEquals("COMPLETED", vo.status());
        assertNotNull(vo.finishedAt());
        assertTrue(vo.reply().startsWith("换成箱式深蹲"));
    }

    @Test
    @DisplayName("学员撤回：已接单也能撤；撤回后不能再撤回")
    void memberCanCancel() {
        Long id = createQa().id();
        service.accept(COACH, id);

        assertEquals("CANCELLED", service.cancel(MEMBER, id).status());
        assertEquals(ErrorCode.CONFLICT, assertThrows(BizException.class,
                () -> service.cancel(MEMBER, id)).getErrorCode());
    }

    @Test
    @DisplayName("撤别人的申请：403；不存在的申请：404")
    void cancelRejectsForeignAndMissing() {
        Long id = createQa().id();

        assertEquals(ErrorCode.FORBIDDEN, assertThrows(BizException.class,
                () -> service.cancel(999L, id)).getErrorCode());
        assertEquals(ErrorCode.NOT_FOUND, assertThrows(BizException.class,
                () -> service.cancel(MEMBER, 12345L)).getErrorCode());
    }

    @Test
    @DisplayName("并发下的乐观失败：条件更新返回 0 行就是 409，而不是静默覆盖")
    void staleTransitionIsConflict() {
        Long id = createQa().id();
        // 模拟"另一个人刚刚改过状态"，让条件更新命中 0 行
        requests.forceZeroRows = true;

        assertEquals(ErrorCode.CONFLICT, assertThrows(BizException.class,
                () -> service.accept(COACH, id)).getErrorCode());
    }

    private CoachRequestVO createQa() {
        return service.create(MEMBER, COACH, RequestType.QA, "动作咨询", "硬拉腰疼怎么办", null);
    }

    // ---------------- 假实现 ----------------

    private static class FakeAuthLookup implements CoachAuthorizationLookup {

        boolean authorized = true;

        @Override
        public boolean hasAuthorization(Long memberId, Long coachId) {
            return authorized;
        }
    }

    private static class FakeOutbox implements OutboxRepository {

        final List<OutboxMessage> saved = new ArrayList<>();

        @Override
        public void save(OutboxMessage message) {
            saved.add(message);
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

    private static class FakeRequestRepository implements CoachRequestRepository {

        private final List<CoachRequest> rows = new ArrayList<>();
        private long seq = 0;
        boolean forceZeroRows = false;

        @Override
        public CoachRequest insert(CoachRequest request) {
            CoachRequest saved = new CoachRequest(++seq, request.memberId(), request.coachId(),
                    request.type(), request.title(), request.content(), request.preferredDate(),
                    RequestStatus.PENDING, null, null, null, LocalDateTime.now());
            rows.add(saved);
            return saved;
        }

        @Override
        public Optional<CoachRequest> findById(Long id) {
            return rows.stream().filter(r -> r.id().equals(id)).findFirst();
        }

        @Override
        public int updateStatus(CoachRequest request, RequestStatus expected) {
            if (forceZeroRows) {
                return 0;
            }
            for (int i = 0; i < rows.size(); i++) {
                CoachRequest row = rows.get(i);
                if (row.id().equals(request.id()) && row.status() == expected) {
                    rows.set(i, request);
                    return 1;
                }
            }
            return 0;
        }

        @Override
        public List<CoachRequest> listByMember(Long memberId, int limit) {
            return rows.stream().filter(r -> r.memberId().equals(memberId)).toList();
        }

        @Override
        public List<CoachRequest> listByCoach(Long coachId, int limit) {
            return rows.stream().filter(r -> r.coachId().equals(coachId)).toList();
        }

        @Override
        public int countPending(Long memberId) {
            return (int) rows.stream()
                    .filter(r -> r.memberId().equals(memberId) && r.status() == RequestStatus.PENDING)
                    .count();
        }
    }
}