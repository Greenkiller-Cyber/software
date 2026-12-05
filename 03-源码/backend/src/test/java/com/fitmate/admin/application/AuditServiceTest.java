package com.fitmate.admin.application;

import com.fitmate.admin.domain.AdminOverview;
import com.fitmate.admin.domain.AdminOverviewRepository;
import com.fitmate.admin.domain.AuditStatus;
import com.fitmate.admin.domain.AuditTargetType;
import com.fitmate.admin.domain.AuditTask;
import com.fitmate.admin.domain.AuditTaskRepository;
import com.fitmate.admin.domain.AuditDecidedEvent;
import com.fitmate.admin.domain.CoachBrief;
import com.fitmate.admin.domain.CoachGateway;
import com.fitmate.admin.domain.TemplateBrief;
import com.fitmate.admin.domain.TemplateGateway;
import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import com.fitmate.common.outbox.OutboxMessage;
import com.fitmate.common.outbox.OutboxRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 审核流程单元测试 —— C2（状态流转）的可验证证据。
 *
 * <p>覆盖四个边界：**谁能提交**、**能不能重复提交**、**驳回要不要写理由**、
 * **同一张工单能不能被处理两次**（并发下两个管理员同时点通过）。
 */
class AuditServiceTest {

    private FakeAuditTaskRepository taskRepository;
    private FakeTemplateGateway templateGateway;
    private FakeCoachGateway coachGateway;
    private FakeOutboxRepository outboxRepository;
    private AuditService service;

    @BeforeEach
    void setUp() {
        taskRepository = new FakeAuditTaskRepository();
        templateGateway = new FakeTemplateGateway();
        coachGateway = new FakeCoachGateway();
        outboxRepository = new FakeOutboxRepository();
        service = new AuditService(taskRepository, templateGateway, coachGateway,
                () -> new AdminOverview(1, 1, 0, 0, 0, 0, BigDecimal.ZERO, 0),
                outboxRepository,
                new ObjectMapper().registerModule(new JavaTimeModule()));
    }

    @Test
    @DisplayName("教练提交自己的草稿：生成待审工单，模板转 PENDING")
    void submitOwnDraftCreatesPendingTask() {
        templateGateway.put(new TemplateBrief(10L, 5L, "DRAFT", 1, "推拉腿 3 分化", "HYPERTROPHY", 3));

        AuditTask task = service.submitTemplate(10L, 5L, "COACH");

        assertNotNull(task.id());
        assertEquals(AuditStatus.PENDING, task.status());
        assertEquals(AuditTargetType.TEMPLATE, task.targetType());
        assertEquals("PENDING", templateGateway.statusOf(10L));
    }

    @Test
    @DisplayName("提交别人的模板：403（不区分存在与否）")
    void submitOthersTemplateForbidden() {
        templateGateway.put(new TemplateBrief(10L, 5L, "DRAFT", 1, "别人的模板", "TONE", 3));

        BizException ex = assertThrows(BizException.class,
                () -> service.submitTemplate(10L, 9L, "COACH"));

        assertEquals(ErrorCode.FORBIDDEN, ex.getErrorCode());
        assertEquals(0, taskRepository.tasks.size(), "越权提交不应产生工单");
    }

    @Test
    @DisplayName("管理员可代教练提交")
    void adminCanSubmitOnBehalf() {
        templateGateway.put(new TemplateBrief(11L, 5L, "REJECTED", 2, "被驳回的模板", "FAT_LOSS", 4));

        AuditTask task = service.submitTemplate(11L, 1L, "ADMIN");

        assertEquals(AuditStatus.PENDING, task.status());
    }

    @Test
    @DisplayName("已在审核中再次提交：409")
    void submitWhilePendingConflicts() {
        templateGateway.put(new TemplateBrief(12L, 5L, "PENDING", 1, "审核中", "TONE", 3));

        BizException ex = assertThrows(BizException.class,
                () -> service.submitTemplate(12L, 5L, "COACH"));

        assertEquals(ErrorCode.CONFLICT, ex.getErrorCode());
    }

    @Test
    @DisplayName("已上架的模板不能再提交：409")
    void submitPublishedConflicts() {
        templateGateway.put(new TemplateBrief(13L, 5L, "PUBLISHED", 1, "已上架", "TONE", 3));

        BizException ex = assertThrows(BizException.class,
                () -> service.submitTemplate(13L, 5L, "COACH"));

        assertEquals(ErrorCode.CONFLICT, ex.getErrorCode());
        assertTrue(ex.getMessage().contains("PUBLISHED"), "提示里应带上当前状态");
    }

    @Test
    @DisplayName("通过：工单 APPROVED，模板 PUBLISHED")
    void approvePublishesTemplate() {
        templateGateway.put(new TemplateBrief(14L, 5L, "DRAFT", 1, "待审模板", "STRENGTH", 3));
        AuditTask task = service.submitTemplate(14L, 5L, "COACH");

        AuditTask decided = service.decide(task.id(), 1L, true, "内容完整，通过");

        assertEquals(AuditStatus.APPROVED, decided.status());
        assertEquals("PUBLISHED", templateGateway.statusOf(14L));
        assertEquals(1, templateGateway.versionOf(14L), "通过不增加版本号");
    }

    @Test
    @DisplayName("驳回必须写理由：400")
    void rejectRequiresComment() {
        templateGateway.put(new TemplateBrief(15L, 5L, "DRAFT", 1, "待审", "TONE", 3));
        AuditTask task = service.submitTemplate(15L, 5L, "COACH");

        BizException ex = assertThrows(BizException.class,
                () -> service.decide(task.id(), 1L, false, "   "));

        assertEquals(ErrorCode.PARAM_INVALID, ex.getErrorCode());
        assertEquals("PENDING", templateGateway.statusOf(15L), "参数校验失败不应改模板状态");
    }

    @Test
    @DisplayName("驳回：模板 REJECTED 且版本 +1（内容已改，旧结论失效）")
    void rejectBumpsVersion() {
        templateGateway.put(new TemplateBrief(16L, 5L, "DRAFT", 3, "待审", "TONE", 3));
        AuditTask task = service.submitTemplate(16L, 5L, "COACH");

        service.decide(task.id(), 1L, false, "动作顺序不合理");

        assertEquals("REJECTED", templateGateway.statusOf(16L));
        assertEquals(4, templateGateway.versionOf(16L), "驳回后版本号应 +1");
        assertEquals("动作顺序不合理", taskRepository.byId(task.id()).comment());
    }

    @Test
    @DisplayName("同一张工单处理两次：第二次 409（条件更新命中 0 行）")
    void decideTwiceConflicts() {
        templateGateway.put(new TemplateBrief(17L, 5L, "DRAFT", 1, "待审", "TONE", 3));
        AuditTask task = service.submitTemplate(17L, 5L, "COACH");
        service.decide(task.id(), 1L, true, "通过");

        BizException ex = assertThrows(BizException.class,
                () -> service.decide(task.id(), 2L, true, "我也通过"));

        assertEquals(ErrorCode.CONFLICT, ex.getErrorCode());
    }

    @Test
    @DisplayName("通过后往 Outbox 发一条审核结果事件（作者能看到通知）")
    void approvePublishesAuditEvent() {
        templateGateway.put(new TemplateBrief(20L, 5L, "DRAFT", 1, "待审", "TONE", 3));
        AuditTask task = service.submitTemplate(20L, 5L, "COACH");

        service.decide(task.id(), 1L, true, "通过");

        assertEquals(1, outboxRepository.messages.size(), "一次决策只该产生一条事件");
        OutboxMessage message = outboxRepository.messages.get(0);
        assertEquals("notify.audit.result", message.eventType());
        assertTrue(message.payload().contains("\"ownerId\":5"), "载荷里必须带作者，否则通知发不出去");
        assertTrue(message.payload().contains("\"approved\":true"));
        assertTrue(message.payload().contains("\"targetType\":\"TEMPLATE\""));
    }

    @Test
    @DisplayName("驳回后的事件带上理由（作者据此知道改什么）")
    void rejectEventCarriesComment() {
        templateGateway.put(new TemplateBrief(21L, 5L, "DRAFT", 1, "待审", "TONE", 3));
        AuditTask task = service.submitTemplate(21L, 5L, "COACH");

        service.decide(task.id(), 1L, false, "动作顺序不合理");

        assertEquals(1, outboxRepository.messages.size());
        assertTrue(outboxRepository.messages.get(0).payload().contains("动作顺序不合理"));
    }

    @Test
    @DisplayName("参数校验失败时不发事件（不能通知一条没发生的结果）")
    void failedDecisionPublishesNothing() {
        templateGateway.put(new TemplateBrief(22L, 5L, "DRAFT", 1, "待审", "TONE", 3));
        AuditTask task = service.submitTemplate(22L, 5L, "COACH");

        assertThrows(BizException.class, () -> service.decide(task.id(), 1L, false, " "));

        assertEquals(0, outboxRepository.messages.size());
    }

    @Test
    @DisplayName("管理员下架已上架模板：状态转 OFFLINE")
    void adminCanOfflinePublishedTemplate() {
        templateGateway.put(new TemplateBrief(30L, 5L, "PUBLISHED", 2, "已上架", "TONE", 3));

        var vo = service.offlineTemplate(30L, 1L, "ADMIN");

        assertEquals("OFFLINE", vo.status());
        assertEquals("OFFLINE", templateGateway.statusOf(30L));
    }

    @Test
    @DisplayName("教练下架自己的上架模板：允许")
    void ownerCoachCanOfflineOwnTemplate() {
        templateGateway.put(new TemplateBrief(31L, 5L, "PUBLISHED", 1, "我的", "TONE", 3));

        service.offlineTemplate(31L, 5L, "COACH");

        assertEquals("OFFLINE", templateGateway.statusOf(31L));
    }

    @Test
    @DisplayName("下架别人的模板：403")
    void offlineOthersTemplateForbidden() {
        templateGateway.put(new TemplateBrief(32L, 5L, "PUBLISHED", 1, "别人的", "TONE", 3));

        BizException ex = assertThrows(BizException.class,
                () -> service.offlineTemplate(32L, 9L, "COACH"));

        assertEquals(ErrorCode.FORBIDDEN, ex.getErrorCode());
        assertEquals("PUBLISHED", templateGateway.statusOf(32L), "越权下架不能改状态");
    }

    @Test
    @DisplayName("草稿不可下架：409（只有 PUBLISHED 能下架）")
    void offlineDraftConflicts() {
        templateGateway.put(new TemplateBrief(33L, 5L, "DRAFT", 1, "草稿", "TONE", 3));

        BizException ex = assertThrows(BizException.class,
                () -> service.offlineTemplate(33L, 5L, "COACH"));

        assertEquals(ErrorCode.CONFLICT, ex.getErrorCode());
        assertTrue(ex.getMessage().contains("DRAFT"), "提示里应带上当前状态");
    }

    @Test
    @DisplayName("重复下架：第二次 409（条件更新命中 0 行）")
    void offlineTwiceConflicts() {
        templateGateway.put(new TemplateBrief(34L, 5L, "PUBLISHED", 1, "已上架", "TONE", 3));
        service.offlineTemplate(34L, 1L, "ADMIN");

        BizException ex = assertThrows(BizException.class,
                () -> service.offlineTemplate(34L, 1L, "ADMIN"));

        assertEquals(ErrorCode.CONFLICT, ex.getErrorCode());
    }

    @Test
    @DisplayName("教练提交资质：生成工单，状态 PENDING 并挂上工单号")
    void coachSubmitsQualification() {
        coachGateway.put(new CoachBrief(5L, "李强", "PENDING", null, 0, null, null));

        var vo = service.submitCoachQualification(5L, 5L, "COACH", "NSCA-CPT", 3, "三年带练经验");

        assertEquals("PENDING", vo.status());
        assertEquals(1, taskRepository.tasks.size());
        assertEquals("COACH", taskRepository.tasks.get(0).targetType().name());
        assertTrue(coachGateway.byId(5L).auditTaskId() != null, "提交后必须挂上工单号");
    }

    @Test
    @DisplayName("提交别人的资质：403")
    void coachSubmitsOthersQualificationForbidden() {
        coachGateway.put(new CoachBrief(5L, "李强", "PENDING", null, 0, null, null));

        BizException ex = assertThrows(BizException.class,
                () -> service.submitCoachQualification(5L, 9L, "COACH", "NSCA-CPT", 3, null));

        assertEquals(ErrorCode.FORBIDDEN, ex.getErrorCode());
        assertEquals(0, taskRepository.tasks.size());
    }

    @Test
    @DisplayName("资质已通过再提交：409")
    void coachAlreadyActiveConflicts() {
        coachGateway.put(new CoachBrief(5L, "李强", "ACTIVE", "NSCA-CPT", 3, null, 8L));

        BizException ex = assertThrows(BizException.class,
                () -> service.submitCoachQualification(5L, 5L, "COACH", "NSCA-CPT", 3, null));

        assertEquals(ErrorCode.CONFLICT, ex.getErrorCode());
    }

    @Test
    @DisplayName("审核中重复提交：409（不能刷工单）")
    void coachUnderReviewConflicts() {
        coachGateway.put(new CoachBrief(5L, "李强", "PENDING", "NSCA-CPT", 3, null, 8L));

        BizException ex = assertThrows(BizException.class,
                () -> service.submitCoachQualification(5L, 5L, "COACH", "ACE", 3, null));

        assertEquals(ErrorCode.CONFLICT, ex.getErrorCode());
        assertEquals(0, taskRepository.tasks.size());
    }

    @Test
    @DisplayName("资质证明留空：400（不产生工单）")
    void coachQualificationRequiresCertification() {
        coachGateway.put(new CoachBrief(5L, "李强", "PENDING", null, 0, null, null));

        BizException ex = assertThrows(BizException.class,
                () -> service.submitCoachQualification(5L, 5L, "COACH", "   ", 3, null));

        assertEquals(ErrorCode.PARAM_INVALID, ex.getErrorCode());
        assertEquals(0, taskRepository.tasks.size());
    }

    @Test
    @DisplayName("资质审核通过：教练转 ACTIVE，并给本人发事件")
    void approveCoachQualification() {
        coachGateway.put(new CoachBrief(5L, "李强", "PENDING", null, 0, null, null));
        service.submitCoachQualification(5L, 5L, "COACH", "NSCA-CPT", 3, null);

        service.decide(taskRepository.tasks.get(0).id(), 1L, true, "材料齐全");

        assertEquals("ACTIVE", coachGateway.byId(5L).status());
        assertEquals(1, outboxRepository.messages.size());
        String payload = outboxRepository.messages.get(0).payload();
        assertTrue(payload.contains("\"targetType\":\"COACH\""));
        assertTrue(payload.contains("\"ownerId\":5"));
    }

    @Test
    @DisplayName("资质被驳回：状态 REJECTED，理由可从「我的资质」读到")
    void rejectCoachQualificationKeepsReason() {
        coachGateway.put(new CoachBrief(5L, "李强", "PENDING", null, 0, null, null));
        service.submitCoachQualification(5L, 5L, "COACH", "NSCA-CPT", 3, null);

        service.decide(taskRepository.tasks.get(0).id(), 1L, false, "证书照片不清晰");

        assertEquals("REJECTED", coachGateway.byId(5L).status());
        var mine = service.myQualification(5L, false);
        assertEquals("REJECTED", mine.status());
        assertEquals("证书照片不清晰", mine.reviewComment());
        assertTrue(mine.canSubmit(), "被驳回后应允许重新提交");
    }

    @Test
    @DisplayName("队列里混排两类对象：模板按名字、教练按「教练资质 · N 年」")
    void queueShowsBothTargetTypes() {
        templateGateway.put(new TemplateBrief(10L, 5L, "PENDING", 1, "推拉腿", "TONE", 3));
        taskRepository.tasks.add(new AuditTask(1L, AuditTargetType.TEMPLATE, 10L,
                AuditStatus.PENDING, null, null, LocalDateTime.now(), null));
        coachGateway.put(new CoachBrief(5L, "李强", "PENDING", "NSCA-CPT", 3, null, 2L));
        taskRepository.tasks.add(new AuditTask(2L, AuditTargetType.COACH, 5L,
                AuditStatus.PENDING, null, null, LocalDateTime.now(), null));

        var queue = service.queue();

        assertEquals(2, queue.size());
        assertEquals("推拉腿", queue.get(0).title());
        assertEquals("李强", queue.get(1).title());
        assertTrue(queue.get(1).subtitle().startsWith("教练资质"));
    }

    @Test
    @DisplayName("工单不存在：404")
    void decideMissingTask() {
        BizException ex = assertThrows(BizException.class,
                () -> service.decide(999L, 1L, true, null));

        assertEquals(ErrorCode.NOT_FOUND, ex.getErrorCode());
    }

    @Test
    @DisplayName("队列：模板被删时显示占位而不是 500")
    void queueToleratesMissingTemplate() {
        taskRepository.tasks.add(new AuditTask(1L, AuditTargetType.TEMPLATE, 404L,
                AuditStatus.PENDING, null, null, LocalDateTime.now(), null));

        var queue = service.queue();

        assertEquals(1, queue.size());
        assertEquals("（对象已不存在）", queue.get(0).title());
    }

    // ---------------------------------------------------------------
    // 测试替身
    // ---------------------------------------------------------------

    private static class FakeAuditTaskRepository implements AuditTaskRepository {

        private final List<AuditTask> tasks = new ArrayList<>();
        private long seq = 0;

        @Override
        public Optional<AuditTask> findById(Long id) {
            return tasks.stream().filter(t -> t.id().equals(id)).findFirst();
        }

        @Override
        public List<AuditTask> listByStatus(AuditStatus status, int limit) {
            return tasks.stream().filter(t -> t.status() == status).limit(limit).toList();
        }

        @Override
        public Optional<AuditTask> findPendingByTarget(AuditTargetType type, Long targetId) {
            return tasks.stream()
                    .filter(t -> t.status() == AuditStatus.PENDING
                            && t.targetType() == type && t.targetId().equals(targetId))
                    .findFirst();
        }

        @Override
        public AuditTask create(AuditTask task) {
            AuditTask saved = new AuditTask(++seq, task.targetType(), task.targetId(),
                    AuditStatus.PENDING, null, null, task.submittedAt(), null);
            tasks.add(saved);
            return saved;
        }

        @Override
        public int decide(Long id, AuditStatus status, Long reviewerId, String comment,
                          LocalDateTime decidedAt) {
            Optional<AuditTask> found = findById(id);
            if (found.isEmpty() || !found.get().isPending()) {
                return 0;
            }
            AuditTask old = found.get();
            tasks.remove(old);
            tasks.add(old.decide(status == AuditStatus.APPROVED, reviewerId, comment, decidedAt));
            return 1;
        }

        AuditTask byId(Long id) {
            return findById(id).orElseThrow();
        }
    }

    private static class FakeTemplateGateway implements TemplateGateway {

        private final Map<Long, TemplateBrief> templates = new HashMap<>();

        void put(TemplateBrief brief) {
            templates.put(brief.id(), brief);
        }

        String statusOf(Long id) {
            return templates.get(id).status();
        }

        int versionOf(Long id) {
            return templates.get(id).version();
        }

        @Override
        public List<TemplateBrief> listByOwner(Long ownerId) {
            return templates.values().stream()
                    .filter(t -> ownerId == null || ownerId.equals(t.ownerId()))
                    .toList();
        }

        @Override
        public Optional<TemplateBrief> find(Long templateId) {
            return Optional.ofNullable(templates.get(templateId));
        }

        @Override
        public void markPending(Long templateId, Long auditTaskId) {
            TemplateBrief old = templates.get(templateId);
            templates.put(templateId, new TemplateBrief(old.id(), old.ownerId(), "PENDING",
                    old.version(), old.name(), old.goal(), old.daysPerWeek()));
        }

        @Override
        public void applyDecision(Long templateId, boolean approved) {
            TemplateBrief old = templates.get(templateId);
            templates.put(templateId, new TemplateBrief(old.id(), old.ownerId(),
                    approved ? "PUBLISHED" : "REJECTED", old.version(), old.name(), old.goal(),
                    old.daysPerWeek()));
        }

        @Override
        public void bumpVersion(Long templateId) {
            TemplateBrief old = templates.get(templateId);
            templates.put(templateId, new TemplateBrief(old.id(), old.ownerId(), old.status(),
                    old.version() + 1, old.name(), old.goal(), old.daysPerWeek()));
        }

        @Override
        public boolean offline(Long templateId) {
            TemplateBrief old = templates.get(templateId);
            if (old == null || !"PUBLISHED".equals(old.status())) {
                return false;
            }
            templates.put(templateId, new TemplateBrief(old.id(), old.ownerId(), "OFFLINE",
                    old.version(), old.name(), old.goal(), old.daysPerWeek()));
            return true;
        }
    }

    private static class FakeCoachGateway implements CoachGateway {

        private final Map<Long, CoachBrief> coaches = new HashMap<>();

        void put(CoachBrief brief) {
            coaches.put(brief.coachId(), brief);
        }

        CoachBrief byId(Long id) {
            return coaches.get(id);
        }

        @Override
        public Optional<CoachBrief> find(Long coachId) {
            return Optional.ofNullable(coaches.get(coachId));
        }

        @Override
        public boolean submit(Long coachId, Long auditTaskId, String certifications, int years, String intro) {
            CoachBrief old = coaches.get(coachId);
            if (old == null || !("REJECTED".equals(old.status()) || "PENDING".equals(old.status()))) {
                return false;
            }
            coaches.put(coachId, new CoachBrief(coachId, old.realName(), "PENDING",
                    certifications, years, intro, auditTaskId));
            return true;
        }

        @Override
        public void applyDecision(Long coachId, boolean approved) {
            CoachBrief old = coaches.get(coachId);
            coaches.put(coachId, new CoachBrief(coachId, old.realName(),
                    approved ? "ACTIVE" : "REJECTED", old.certifications(), old.years(),
                    old.intro(), old.auditTaskId()));
        }
    }

    /** 记录写进 Outbox 的事件：验证"决策一定伴随事件"，不必真的连数据库。 */
    private static class FakeOutboxRepository implements OutboxRepository {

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
