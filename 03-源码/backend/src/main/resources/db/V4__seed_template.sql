-- =====================================================================
-- V4__seed_template.sql  训练模板（已发布）
--
-- 计划模块需要一个"已发布"模板才能生成计划。这里给两套：
--   1) 增肌 · 上下肢分化（每周 3 练）—— 匹配默认档案目标 HYPERTROPHY
--   2) 减脂 · 全身循环（每周 4 练）—— 目标 FAT_LOSS
--
-- 状态直接置 PUBLISHED 并写 published_at，跳过审核流：
-- 模板创建→审核→上架属于"教练服务 + 管理端"模块（第 11 周），
-- 本阶段只需要"可被计划的模板"这个前置数据。
--
-- 幂等：按 (owner_id, name) 判重，已存在则跳过。
-- =====================================================================

-- 1) 增肌 · 上下肢分化（owner = 教练 2）
INSERT INTO t_template (owner_id, name, goal, days_per_week, status, version, published_at)
SELECT 2, '增肌 · 上下肢分化', 'HYPERTROPHY', 3, 'PUBLISHED', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM t_template WHERE owner_id = 2 AND name = '增肌 · 上下肢分化');

SET @tpl_hyper = (SELECT id FROM t_template WHERE owner_id = 2 AND name = '增肌 · 上下肢分化' LIMIT 1);

INSERT INTO t_template_item (template_id, day_index, order_no, exercise_id, sets, reps, rest_sec)
SELECT * FROM (
    SELECT @tpl_hyper AS template_id, 1 AS day_index, 1 AS order_no, 1  AS exercise_id, 4 AS sets, 8  AS reps, 120 AS rest_sec UNION ALL
    SELECT @tpl_hyper, 1, 2, 7,  3, 10, 90  UNION ALL
    SELECT @tpl_hyper, 1, 3, 2,  3, 12, 60  UNION ALL
    SELECT @tpl_hyper, 1, 4, 10, 3, 12, 60  UNION ALL
    SELECT @tpl_hyper, 2, 1, 5,  4, 6,  180 UNION ALL
    SELECT @tpl_hyper, 2, 2, 6,  3, 8,  120 UNION ALL
    SELECT @tpl_hyper, 2, 3, 11, 3, 45, 60  UNION ALL
    SELECT @tpl_hyper, 3, 1, 4,  4, 8,  120 UNION ALL
    SELECT @tpl_hyper, 3, 2, 3,  3, 6,  120 UNION ALL
    SELECT @tpl_hyper, 3, 3, 8,  3, 15, 60  UNION ALL
    SELECT @tpl_hyper, 3, 4, 9,  3, 12, 60
) AS rows_
WHERE NOT EXISTS (SELECT 1 FROM t_template_item WHERE template_id = @tpl_hyper);

-- 2) 减脂 · 全身循环（owner = 教练 2）
INSERT INTO t_template (owner_id, name, goal, days_per_week, status, version, published_at)
SELECT 2, '减脂 · 全身循环', 'FAT_LOSS', 4, 'PUBLISHED', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM t_template WHERE owner_id = 2 AND name = '减脂 · 全身循环');

SET @tpl_fat = (SELECT id FROM t_template WHERE owner_id = 2 AND name = '减脂 · 全身循环' LIMIT 1);

INSERT INTO t_template_item (template_id, day_index, order_no, exercise_id, sets, reps, rest_sec)
SELECT * FROM (
    SELECT @tpl_fat AS template_id, 1 AS day_index, 1 AS order_no, 5  AS exercise_id, 3 AS sets, 15 AS reps, 45 AS rest_sec UNION ALL
    SELECT @tpl_fat, 1, 2, 1,  3, 15, 45 UNION ALL
    SELECT @tpl_fat, 1, 3, 11, 3, 60, 45 UNION ALL
    SELECT @tpl_fat, 2, 1, 4,  3, 15, 45 UNION ALL
    SELECT @tpl_fat, 2, 2, 7,  3, 15, 45 UNION ALL
    SELECT @tpl_fat, 2, 3, 12, 3, 20, 45 UNION ALL
    SELECT @tpl_fat, 3, 1, 6,  3, 12, 45 UNION ALL
    SELECT @tpl_fat, 3, 2, 4,  3, 15, 45 UNION ALL
    SELECT @tpl_fat, 3, 3, 8,  3, 20, 45 UNION ALL
    SELECT @tpl_fat, 4, 1, 3,  3, 10, 45 UNION ALL
    SELECT @tpl_fat, 4, 2, 5,  3, 15, 45 UNION ALL
    SELECT @tpl_fat, 4, 3, 10, 3, 20, 45
) AS rows_
WHERE NOT EXISTS (SELECT 1 FROM t_template_item WHERE template_id = @tpl_fat);

SELECT t.id, t.name, t.goal, t.days_per_week, COUNT(i.id) AS items
FROM t_template t
         LEFT JOIN t_template_item i ON i.template_id = t.id
WHERE t.status = 'PUBLISHED'
GROUP BY t.id, t.name, t.goal, t.days_per_week;