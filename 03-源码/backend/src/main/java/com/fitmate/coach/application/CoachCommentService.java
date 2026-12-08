package com.fitmate.coach.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitmate.coach.domain.Coach;
import com.fitmate.coach.domain.CoachComment;
import com.fitmate.coach.domain.CoachCommentRepository;
import com.fitmate.coach.domain.CoachCommentView;
import com.fitmate.coach.domain.CoachRepository;
import com.fitmate.coach.domain.CommentAddedEvent;
import com.fitmate.coach.domain.CommentTarget;
import com.fitmate.coach.domain.CommentTargetGateway;
import com.fitmate.coach.domain.MemberAccessPort;
import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import com.fitmate.common.outbox.OutboxMessage;
import com.fitmate.common.outbox.OutboxRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 教练点评（FR-19）。
 *
 * <p>四条规则，每条都对应一个真实会被问的场景：
 * <ol>
 *   <li><b>必须已授权</b>：收回授权后连历史点评都看不到 —— 授权是"能不能碰我的数据"的开关，
 *       点评是数据的一种。</li>
 *   <li><b>对象必须属于该学员</b>：只校验授权不校验归属的话，教练可以给自己班的 A 学员授权下
 *       去点评 B 学员的训练（B 的训练 ID 是自增的，很容易猜到）。</li>
 *   <li><b>一处只能评一次</b>：重复点评会让学员收到两条几乎一样的内容，且列表里分不清哪条是最新的。</li>
 *   <li><b>发事件而不是直接写通知</b>：`coach` 不该依赖 `notify`（见 ADR-007 的分发原则）。</li>
 * </ol>
 */
@Service
public class CoachCommentService {

    private static final Logger log = LoggerFactory.getLogger(CoachCommentService.class);

    /** 列表上限：个人端不需要翻页，给最近 50 条足够。 */
    private static final int MAX_LIST = 50;

    private final CoachCommentRepository commentRepository;
    private final CommentTargetGateway targetGateway;
    private final MemberAccessPort accessPort;
    private final CoachRepository coachRepository;
    private final OutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;

    public CoachCommentService(CoachCommentRepository commentRepository,
                               CommentTargetGateway targetGateway,
                               MemberAccessPort accessPort,
                               CoachRepository coachRepository,
                               OutboxRepository outboxRepository,
                               ObjectMapper objectMapper) {
        this.commentRepository = commentRepository;
        this.targetGateway = targetGateway;
        this.accessPort = accessPort;
        this.coachRepository = coachRepository;
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
    }

    /**
     * 教练给某个学员的某次训练 / 某条计划写点评。
     *
     * @param rating 1–5，可空；空表示"只说两句不打分"
     * @throws BizException 403 未授权 / 404 对象不属于该学员 / 409 已点评过 / 400 内容或评分非法
     */
    @Transactional
    public CoachComment comment(Long coachId, Long memberId, String targetType, Long targetId,
                                Integer rating, String content) {
        if (memberId == null || targetId == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "学员与点评对象不能为空");
        }
        CommentTarget target = parseTarget(targetType);
        String text = validateContent(content);
        validateRating(rating);

        // 先验授权，再验归属：顺序反了会把"这个对象存不存在"泄露给没授权的人
        accessPort.requireAuthorized(coachId, memberId);

        if (!targetGateway.belongsTo(memberId, target, targetId)) {
            throw new BizException(ErrorCode.NOT_FOUND, "点评对象不存在，或不属于该学员");
        }
        if (commentRepository.exists(coachId, target, targetId)) {
            throw new BizException(ErrorCode.CONFLICT, "你已经点评过这条记录了");
        }

        CoachComment saved = commentRepository.save(new CoachComment(null, coachId, memberId,
                target, targetId, rating, text, null));

        publish(saved, coachNameOf(coachId));
        return saved;
    }

    /** 教练查看自己给某学员发过的点评（写之前先看看说过什么，避免自相矛盾）。 */
    @Transactional(readOnly = true)
    public List<CoachCommentView> listForCoach(Long coachId, Long memberId) {
        accessPort.requireAuthorized(coachId, memberId);
        return commentRepository.listByCoachAndMember(coachId, memberId, MAX_LIST);
    }

    /** 学员查看收到的点评（含已收回授权的历史点评？不含 —— 收回后教练的数据访问权一并失效）。 */
    @Transactional(readOnly = true)
    public List<CoachCommentView> listMine(Long memberId) {
        return commentRepository.listByMember(memberId, MAX_LIST);
    }

    private CommentTarget parseTarget(String raw) {
        try {
            return CommentTarget.of(raw);
        } catch (IllegalArgumentException e) {
            throw new BizException(ErrorCode.PARAM_INVALID, e.getMessage());
        }
    }

    private String validateContent(String content) {
        String text = content == null ? "" : content.trim();
        if (text.length() < CoachComment.MIN_CONTENT) {
            throw new BizException(ErrorCode.PARAM_INVALID,
                    "点评至少 " + CoachComment.MIN_CONTENT + " 个字：\"加油\"这类话对学员没有信息量");
        }
        if (text.length() > CoachComment.MAX_CONTENT) {
            throw new BizException(ErrorCode.PARAM_INVALID,
                    "点评不能超过 " + CoachComment.MAX_CONTENT + " 个字");
        }
        return text;
    }

    private void validateRating(Integer rating) {
        if (rating == null) {
            return;
        }
        if (rating < CoachComment.MIN_RATING || rating > CoachComment.MAX_RATING) {
            throw new BizException(ErrorCode.PARAM_INVALID, "评分需在 1–5 之间");
        }
    }

    private String coachNameOf(Long coachId) {
        return coachRepository.findById(coachId)
                .map(Coach::realName)
                .filter(name -> name != null && !name.isBlank())
                .orElse("你的教练");
    }

    private void publish(CoachComment comment, String coachName) {
        CommentAddedEvent event = CommentAddedEvent.of(comment, coachName);
        try {
            String payload = objectMapper.writeValueAsString(event);
            outboxRepository.save(OutboxMessage.newPending(CommentAddedEvent.TYPE, payload));
        } catch (JsonProcessingException e) {
            // 点评已经落库，通知失败不该回滚点评本身 —— 记日志，由人工/补偿处理
            log.warn("点评事件序列化失败 commentId={}", comment.id(), e);
        }
    }
}