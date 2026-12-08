package com.fitmate.coach.domain;

/**
 * 点评已发布事件。
 *
 * <p>为什么点评要发事件而不是直接写通知表：`coach` 不该依赖 `notify`。
 * 事件经由 outbox 投递，通知模块自己决定文案与渠道 —— 将来加短信/邮件时，
 * 点评模块一行都不用改。
 *
 * @param eventId 幂等键：`COMMENT:{id}:v1`。带版本是为了将来改文案时能重发一次
 *                （旧事件被消费过，新版本号才会被当新事件）。
 */
public record CommentAddedEvent(
        String eventId,
        Long commentId,
        Long coachId,
        String coachName,
        Long memberId,
        String targetType,
        Long targetId,
        Integer rating,
        String content
) {

    public static final String TYPE = "notify.coach.comment";

    public static final String VERSION = "v1";

    public static CommentAddedEvent of(CoachComment comment, String coachName) {
        return new CommentAddedEvent(
                "COMMENT:" + comment.id() + ":" + VERSION,
                comment.id(),
                comment.coachId(),
                coachName,
                comment.memberId(),
                comment.targetType().name(),
                comment.targetId(),
                comment.rating(),
                comment.content()
        );
    }
}