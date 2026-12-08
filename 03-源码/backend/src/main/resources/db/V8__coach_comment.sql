-- ---------------------------------------------------------------
-- V8 教练点评（FR-19）
--
-- 设计要点：
--   1. 点评挂在一个**具体对象**上（一次训练会话 / 一条计划），而不是"挂在学员身上"。
--      挂人身上会产生"这条点评是说哪次训练"的歧义，也无法做"这个动作我建议换成 X"的定向反馈。
--   2. 追加写、不提供删除：点评是学员已经收到的反馈，删掉会让对方以为记录丢了；
--      要更正就再发一条 —— 因此没有 deleted 字段，也不做逻辑删除。
--   3. (coach_id, target_type, target_id) 唯一：同一教练对同一对象只点评一次，
--      重复提交由数据库挡住（应用层查一次只是为了让 409 报得好看，不是唯一性依据）。
-- ---------------------------------------------------------------
CREATE TABLE t_coach_comment (
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    coach_id    BIGINT UNSIGNED NOT NULL                COMMENT '点评人（= t_coach.coach_id = t_user.id）',
    member_id   BIGINT UNSIGNED NOT NULL                COMMENT '被点评的学员',
    target_type ENUM('SESSION','PLAN') NOT NULL         COMMENT '对象类型：一次训练 / 一条计划',
    target_id   BIGINT UNSIGNED NOT NULL                COMMENT '对象 ID',
    rating      TINYINT UNSIGNED NULL                   COMMENT '主观评分 1–5，可空',
    content     VARCHAR(500)    NOT NULL                COMMENT '点评正文',
    created_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_coach_target (coach_id, target_type, target_id),
    KEY idx_member_created (member_id, created_at),
    CONSTRAINT fk_comment_coach  FOREIGN KEY (coach_id)  REFERENCES t_user (id),
    CONSTRAINT fk_comment_member FOREIGN KEY (member_id) REFERENCES t_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='教练点评（FR-19）';