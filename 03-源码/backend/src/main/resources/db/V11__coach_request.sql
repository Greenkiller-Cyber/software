-- V11：带训 / 答疑申请（FR-20，无支付）
--
-- 为什么需要它：教练服务不能只有"教练点评"——点评是教练主动，学员想要帮助时没有入口。
-- 这是唯一一条"学员发起、教练响应"的流程，也是第三个状态机（审核 / 徽章之后）。
--
-- 状态机：PENDING → ACCEPTED → COMPLETED，PENDING/ACCEPTED → CANCELLED（学员可撤）
-- 每次流转都用带条件的 UPDATE（WHERE status = 期望值），并发下只有一个人能成功。
--
-- 没有 deleted 列：申请是双方都看得到的约定事务，删掉会让对方的历史凭空消失；
-- "不想要了"是 CANCELLED，不是删除。

CREATE TABLE IF NOT EXISTS `t_coach_request` (
  `id`             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `member_id`      BIGINT UNSIGNED NOT NULL COMMENT '发起学员',
  `coach_id`       BIGINT UNSIGNED NOT NULL COMMENT '被申请的教练（= t_coach.coach_id）',
  `type`           ENUM('TRAINING','QA') NOT NULL COMMENT 'TRAINING=带训预约，QA=答疑',
  `title`          VARCHAR(80)  NOT NULL COMMENT '一句话说清要什么',
  `content`        VARCHAR(500) NOT NULL COMMENT '详细说明：目标/部位/时间/具体问题',
  `preferred_date` DATE         DEFAULT NULL COMMENT '期望日期（答疑可空）',
  `status`         ENUM('PENDING','ACCEPTED','COMPLETED','CANCELLED') NOT NULL DEFAULT 'PENDING' COMMENT '状态',
  `reply`          VARCHAR(500) DEFAULT NULL COMMENT '教练回复（完成时填写）',
  `decided_at`     DATETIME     DEFAULT NULL COMMENT '接单 / 取消时间',
  `finished_at`    DATETIME     DEFAULT NULL COMMENT '完成时间',
  `created_at`     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at`     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_member_status` (`member_id`, `status`, `created_at`),
  KEY `idx_coach_status` (`coach_id`, `status`, `created_at`),
  CONSTRAINT `fk_req_member` FOREIGN KEY (`member_id`) REFERENCES `t_user` (`id`),
  CONSTRAINT `fk_req_coach` FOREIGN KEY (`coach_id`) REFERENCES `t_user` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='带训/答疑申请（FR-20）';