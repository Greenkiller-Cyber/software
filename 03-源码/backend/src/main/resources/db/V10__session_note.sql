-- V10：训练笔记与照片（FR-16）
--
-- 为什么单独一张表而不是给 t_workout_session 加两列：
-- `t_workout_session` 是"不可变事实"（开始/结束/时长），笔记是可以反复改的补充说明。
-- 混在一起会让"会话记录能不能改"这个边界变模糊。1:1 关联表既保住不可变语义，又允许覆盖更新。
--
-- 照片只存相对 URL（`/files/session-11/xxx.jpg`），不存 BLOB：
-- 单机部署下文件落在 `fitmate.upload-dir`（默认 ./uploads），由静态资源映射对外提供；
-- 换对象存储时只需替换 PhotoStoragePort 的实现，表结构不用动。

CREATE TABLE IF NOT EXISTS `t_session_note` (
  `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `session_id`  BIGINT UNSIGNED NOT NULL COMMENT '所属会话（1:1）',
  `member_id`   BIGINT UNSIGNED NOT NULL COMMENT '作者，冗余存一份便于按人查，避免每次都 JOIN 会话',
  `note`        VARCHAR(500)    DEFAULT NULL COMMENT '训练感受 / 动作问题（可空：只传照片也算有效记录）',
  `photo_urls`  JSON            DEFAULT NULL COMMENT '照片相对 URL 数组，最多 5 张',
  `created_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_session_note` (`session_id`),
  KEY `idx_member_created` (`member_id`, `created_at`),
  CONSTRAINT `fk_note_session` FOREIGN KEY (`session_id`) REFERENCES `t_workout_session` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_note_member` FOREIGN KEY (`member_id`) REFERENCES `t_user` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='训练笔记与照片（FR-16）';