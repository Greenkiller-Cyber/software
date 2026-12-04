-- =====================================================================
-- V5__seed_pending_template.sql  待审模板（审核流的演示数据）
--
-- 为什么需要：V4 的两套模板直接置 PUBLISHED，跳过了审核。
-- 但审核流（FR-08 / IF-05）要能演示，就必须有一条"DRAFT 状态、等教练提交"的模板。
-- 这里给教练 2 建一个草稿模板，不发布。
--
-- 演示顺序：
--   1) 教练登录 → POST /api/v1/templates/{id}/submit
--   2) 管理员登录 → GET /api/v1/audits → POST /api/v1/audits/{id}/decision
--
-- 幂等：按 (owner_id, name) 判重，重复执行不会产生第二条。
-- =====================================================================

INSERT INTO t_template (owner_id, name, goal, days_per_week, status, version)
SELECT 2, '新手 · 全身 2 练（待审）', 'TONE', 2, 'DRAFT', 1
WHERE NOT EXISTS (SELECT 1 FROM t_template WHERE owner_id = 2 AND name = '新手 · 全身 2 练（待审）');

SET @tpl_draft = (SELECT id FROM t_template WHERE owner_id = 2 AND name = '新手 · 全身 2 练（待审）' LIMIT 1);

INSERT INTO t_template_item (template_id, day_index, order_no, exercise_id, sets, reps, rest_sec)
SELECT * FROM (
    SELECT @tpl_draft AS template_id, 1 AS day_index, 1 AS order_no, 5 AS exercise_id, 3 AS sets, 8 AS reps, 120 AS rest_sec UNION ALL
    SELECT @tpl_draft, 1, 2, 1,  3, 10, 90  UNION ALL
    SELECT @tpl_draft, 1, 3, 4,  3, 10, 90  UNION ALL
    SELECT @tpl_draft, 2, 1, 6,  3, 8,  120 UNION ALL
    SELECT @tpl_draft, 2, 2, 7,  3, 12, 60  UNION ALL
    SELECT @tpl_draft, 2, 3, 11, 3, 40, 60
) AS rows_
WHERE NOT EXISTS (SELECT 1 FROM t_template_item WHERE template_id = @tpl_draft);