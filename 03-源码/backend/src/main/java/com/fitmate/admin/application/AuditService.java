package com.fitmate.admin.application;

import com.fitmate.admin.application.dto.AuditQueueItemVO;
import com.fitmate.admin.application.dto.AuditTaskVO;
import com.fitmate.admin.application.dto.TemplateBriefVO;
import com.fitmate.admin.domain.AdminOverview;
import com.fitmate.admin.domain.AdminOverviewRepository;
import com.fitmate.admin.domain.AuditStatus;
import com.fitmate.admin.domain.AuditTask;
import com.fitmate.admin.domain.AuditTaskRepository;
import com.fitmate.admin.domain.AuditTargetType;
import com.fitmate.admin.domain.TemplateAuditedEvent;
import com.fitmate.admin.domain.TemplateBrief;
import com.fitmate.admin.domain.TemplateGateway;
import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import com.fitmate.common.outbox.OutboxMessage;
import com.fitmate.common.outbox.OutboxRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 审核用例：模板提交 → 管理员决定 → 状态落到模板。
 *
 * <p>业务规则（都在这一层，控制器不判）：
 * <ol>
 *   <li>提交人必须是**模板创建者本人**或管理员；</li>
 *   <li>只有 DRAFT / REJECTED 的模板能提交，重复提交 → 409；</li>
 *   <li>驳回必须写意见（否则提交人不知道为什么被拒）；</li>
 *   <li>一张工单只能处理一次，第二次 → 409（靠条件更新，不靠先查）。</li>
 * </ol>
 */
@Service
public class AuditService {

    /** 一次最多取 100 条待审，避免管理端一次拉全表。 */
    private static final int MAX_QUEUE = 100;

    private final AuditTaskRepository auditTaskRepository;
    private final TemplateGateway templateGateway;
    private final AdminOverviewRepository adminOverviewRepository;
    private final OutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;

    public AuditService(AuditTaskRepository auditTaskRepository,
                        TemplateGateway templateGateway,
                        AdminOverviewRepository adminOverviewRepository,
                        OutboxRepository outboxRepository,
                        ObjectMapper objectMapper) {
        this.auditTaskRepository = auditTaskRepository;
        this.templateGateway = templateGateway;
        this.adminOverviewRepository = adminOverviewRepository;
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
    }

    /**
     * 提交模板待审（教练提交自己的，管理员可代提交）。
     */
    @Transactional
    public AuditTask submitTemplate(Long templateId, Long operatorId, String operatorRole) {
        if (templateId == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "模板 ID 不能为空");
        }
        TemplateBrief template = templateGateway.find(templateId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "模板不存在"));

        boolean isAdmin = "ADMIN".equals(operatorRole);
        if (!isAdmin && !template.ownerId().equals(operatorId)) {
            // 不给"存在但不是我创建"的区分，统一 403（防 ID 探测）
            throw new BizException(ErrorCode.FORBIDDEN, "只能提交自己创建的模板");
        }
        if (template.isPending()) {
            throw new BizException(ErrorCode.CONFLICT, "该模板已在审核中，请等待结果");
        }
        if (!template.isSubmittable()) {
            throw new BizException(ErrorCode.CONFLICT, "当前状态不可提交审核：" + template.status());
        }

        LocalDateTime now = LocalDateTime.now();
        AuditTask task = auditTaskRepository.create(
                AuditTask.pending(AuditTargetType.TEMPLATE, templateId, now));
        templateGateway.markPending(templateId, task.id());
        return task;
    }

    /**
     * 待审队列（管理员）。
     */
    public List<AuditTask> pendingQueue() {
        return auditTaskRepository.listByStatus(AuditStatus.PENDING, MAX_QUEUE);
    }

    /**
     * 待审队列（带对象摘要）。管理端直接渲染这一份，不需要逐条再查模板。
     *
     * <p>模板被删但工单还在的情况不报错：显示「对象已不存在」，让管理员能把它驳回掉，
     * 而不是让整个队列 500。
     */
    public List<AuditQueueItemVO> queue() {
        return auditTaskRepository.listByStatus(AuditStatus.PENDING, MAX_QUEUE).stream()
                .map(this::toQueueItem)
                .toList();
    }

    private AuditQueueItemVO toQueueItem(AuditTask task) {
        if (task.targetType() != AuditTargetType.TEMPLATE) {
            return AuditQueueItemVO.missingTarget(task);
        }
        return templateGateway.find(task.targetId())
                .map(brief -> AuditQueueItemVO.of(task, brief.name(), brief.subtitle(), brief.version()))
                .orElseGet(() -> AuditQueueItemVO.missingTarget(task));
    }

    /**
     * 我的模板（管理员传 null 看全部）。教练只看到自己的，避免看到别人的草稿内容。
     */
    public List<TemplateBriefVO> myTemplates(Long operatorId, String operatorRole) {
        Long ownerId = "ADMIN".equals(operatorRole) ? null : operatorId;
        return templateGateway.listByOwner(ownerId).stream()
                .map(TemplateBriefVO::from)
                .toList();
    }

    /**
     * 单条工单（处理完回给前端用）。
     */
    public AuditTaskVO detail(Long taskId) {
        AuditTask task = auditTaskRepository.findById(taskId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "工单不存在"));
        return AuditTaskVO.from(task);
    }

    /**
     * 审核决定。
     *
     * @param approved true = 通过上架；false = 驳回
     * @param comment  意见，驳回时必填
     */
    @Transactional
    public AuditTask decide(Long taskId, Long adminId, boolean approved, String comment) {
        if (taskId == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "工单 ID 不能为空");
        }
        String trimmed = comment == null ? "" : comment.trim();
        if (!approved && trimmed.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "驳回必须填写理由");
        }
        if (trimmed.length() > 500) {
            throw new BizException(ErrorCode.PARAM_INVALID, "审核意见不能超过 500 字");
        }

        AuditTask task = auditTaskRepository.findById(taskId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "工单不存在"));
        if (!task.isPending()) {
            throw new BizException(ErrorCode.CONFLICT, "该工单已处理，不能重复操作");
        }

        AuditStatus target = approved ? AuditStatus.APPROVED : AuditStatus.REJECTED;
        int affected = auditTaskRepository.decide(taskId, target, adminId,
                trimmed.isEmpty() ? null : trimmed, LocalDateTime.now());
        if (affected == 0) {
            // 条件更新没命中：并发下已被另一个管理员处理
            throw new BizException(ErrorCode.CONFLICT, "该工单已被处理，请刷新");
        }

        AuditTask decided = task.decide(approved, adminId,
                trimmed.isEmpty() ? null : trimmed, LocalDateTime.now());

        if (task.targetType() == AuditTargetType.TEMPLATE) {
            templateGateway.applyDecision(task.targetId(), approved);
            if (!approved) {
                // 驳回意味着内容要改：版本 +1，旧审核结论不再代表当前内容
                templateGateway.bumpVersion(task.targetId());
            }
            publishAudited(decided);
        }
        return decided;
    }

    /**
     * 审核结果发事件（`notify.audit.result`），与决策同一事务落 Outbox。
     *
     * <p>不直接写通知：通知多一次插入，失败会把决策一起回滚 ——
     * 管理员点了通过却报错，是最难解释的失败（见 {@link TemplateAuditedEvent}）。
     * 模板不存在时拿不到作者，就不发通知（审核对象被删属于异常路径，不阻塞决策）。
     */
    private void publishAudited(AuditTask decided) {
        Long ownerId = templateGateway.find(decided.targetId())
                .map(TemplateBrief::ownerId)
                .orElse(null);
        TemplateAuditedEvent event = TemplateAuditedEvent.of(decided, ownerId, decided.comment());
        try {
            outboxRepository.save(OutboxMessage.newPending(event.type(),
                    objectMapper.writeValueAsString(event)));
        } catch (JsonProcessingException e) {
            // 事件序列化失败不能让已经落库的审核决定回滚：记日志，宁可少一条通知
            throw new IllegalStateException("审核结果事件序列化失败，已回滚决策", e);
        }
    }

    /**
     * 下架模板（`PUBLISHED → OFFLINE`）。
     *
     * <p>规则：管理员可下架任意已上架模板，教练只能下架**自己**的；条件更新只认 `PUBLISHED`，
     * 所以「已下架 / 待审核 / 已驳回」再点一次会得到 409，而不是把状态改成错误的值。
     *
     * <p>下架不影响历史计划：计划在生成时已把结构写进 `snapshot_json`（§4.3），
     * 这也是"下架"能做得这么轻的前提。
     *
     * @return 下架后的模板摘要
     */
    @Transactional
    public TemplateBriefVO offlineTemplate(Long templateId, Long operatorId, String operatorRole) {
        if (templateId == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "模板 ID 不能为空");
        }
        TemplateBrief template = templateGateway.find(templateId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "模板不存在"));

        boolean isAdmin = "ADMIN".equals(operatorRole);
        if (!isAdmin && !template.ownerId().equals(operatorId)) {
            throw new BizException(ErrorCode.FORBIDDEN, "只能下架自己创建的模板");
        }
        if (!template.isPublished()) {
            throw new BizException(ErrorCode.CONFLICT, "只有已上架的模板可以下架，当前状态：" + template.status());
        }
        if (!templateGateway.offline(templateId)) {
            throw new BizException(ErrorCode.CONFLICT, "该模板已被下架，请刷新");
        }
        return TemplateBriefVO.from(templateGateway.find(templateId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "模板不存在")));
    }

    /**
     * 运营看板。
     */
    public AdminOverview overview() {
        return adminOverviewRepository.load();
    }
}
