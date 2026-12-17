-- =====================================================================
-- V5__seed_pending_template.sql  待审模板（审核流的演示数据）
--
-- 为什么需要：V4 的六套模板直接置 PUBLISHED，跳过了审核。
-- 但审核流（FR-08 / IF-05）要能演示，就必须有"DRAFT 状态、等教练提交"的模板。
-- 这里给刘亮（教练 11）建一个草稿，内容是减脂两周适应期，不与 V4 的草稿重复。
--
-- 演示顺序：
--   1) 教练登录 → 我的模板 → 提交审核（POST /api/v1/templates/{id}/submit）
--   2) 管理员登录 → 审核中心 → 通过 / 驳回（POST /api/v1/audits/{id}/decision）
--
-- 幂等：按 (owner_id, name) 判重，重复执行不会产生第二条。
-- =====================================================================

INSERT INTO t_template (owner_id, name, goal, days_per_week, status, version)
SELECT 11, '减脂 · 两周适应（待审）', 'FAT_LOSS', 2, 'DRAFT', 1
WHERE NOT EXISTS (SELECT 1 FROM t_template WHERE owner_id = 11 AND name = '减脂 · 两周适应（待审）');

SET @tpl_draft = (SELECT id FROM t_template WHERE owner_id = 11 AND name = '减脂 · 两周适应（待审）' LIMIT 1);

INSERT INTO t_template_item (template_id, day_index, order_no, exercise_id, sets, reps, rest_sec)
SELECT * FROM (
    SELECT @tpl_draft AS template_id, 1 AS day_index, 1 AS order_no, 5 AS exercise_id, 3 AS sets, 15 AS reps, 60 AS rest_sec UNION ALL
    SELECT @tpl_draft AS template_id, 1 AS day_index, 2 AS order_no, 1 AS exercise_id, 3 AS sets, 15 AS reps, 60 AS rest_sec UNION ALL
    SELECT @tpl_draft AS template_id, 1 AS day_index, 3 AS order_no, 11 AS exercise_id, 3 AS sets, 45 AS reps, 45 AS rest_sec UNION ALL
    SELECT @tpl_draft AS template_id, 2 AS day_index, 1 AS order_no, 6 AS exercise_id, 3 AS sets, 12 AS reps, 60 AS rest_sec UNION ALL
    SELECT @tpl_draft AS template_id, 2 AS day_index, 2 AS order_no, 7 AS exercise_id, 3 AS sets, 15 AS reps, 60 AS rest_sec UNION ALL
    SELECT @tpl_draft AS template_id, 2 AS day_index, 3 AS order_no, 12 AS exercise_id, 3 AS sets, 20 AS reps, 45 AS rest_sec
) AS rows_
WHERE NOT EXISTS (SELECT 1 FROM t_template_item WHERE template_id = @tpl_draft);