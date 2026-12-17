-- =====================================================================
-- V4__seed_template.sql  多教练训练模板（2026-12-17 重写）
--
-- 设计意图：
--   之前只有 1 个教练的 2 套模板（增肌/减脂各一），会员"选无可选"——
--   无论什么目标都是同一套动作、同一套组次。这份种子给每个专项匹配模板。
--
-- 模板清单（均为 PUBLISHED，跳过审核流作为初始数据）：
--   张俊杰(10)：增肌·五分化（5 天）、增肌·上下肢分化（4 天）
--   刘亮(11)  ：减脂·HIIT 循环（4 天）、减脂·空腹有氧（3 天）
--   王晋杰(12)：塑形·全身循环（3 天）、新手入门·全身 2 练（2 天）
--
-- 会员选模板逻辑（见 PlanView）：不是自动匹配档案 goal，
--   而是列出全部已发布模板，会员根据自己的目标手动点一个。
-- =====================================================================

-- 1) 张俊杰：增肌·五分化（5 天/周，针对大重量低次数）
INSERT INTO t_template (owner_id, name, goal, days_per_week, status, version, published_at)
SELECT 10, '增肌·五分化', 'HYPERTROPHY', 5, 'PUBLISHED', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM t_template WHERE owner_id=10 AND name='增肌·五分化');
SET @tp1 = (SELECT id FROM t_template WHERE owner_id=10 AND name='增肌·五分化' LIMIT 1);
INSERT INTO t_template_item (template_id, day_index, order_no, exercise_id, sets, reps, rest_sec)
SELECT * FROM (
    SELECT @tp1 AS template_id, 1 AS day_index, 1 AS order_no, 1 AS exercise_id, 5 AS sets, 5 AS reps, 180 AS rest_sec UNION ALL SELECT @tp1 AS template_id, 1 AS day_index, 2 AS order_no, 2 AS exercise_id, 4 AS sets, 10 AS reps, 90 AS rest_sec UNION ALL SELECT @tp1 AS template_id, 1 AS day_index, 3 AS order_no, 10 AS exercise_id, 3 AS sets, 12 AS reps, 60 AS rest_sec UNION ALL
    SELECT @tp1 AS template_id, 2 AS day_index, 1 AS order_no, 5 AS exercise_id, 5 AS sets, 5 AS reps, 180 AS rest_sec UNION ALL SELECT @tp1 AS template_id, 2 AS day_index, 2 AS order_no, 6 AS exercise_id, 4 AS sets, 8 AS reps, 120 AS rest_sec UNION ALL SELECT @tp1 AS template_id, 2 AS day_index, 3 AS order_no, 11 AS exercise_id, 3 AS sets, 45 AS reps, 60 AS rest_sec UNION ALL
    SELECT @tp1 AS template_id, 3 AS day_index, 1 AS order_no, 4 AS exercise_id, 4 AS sets, 8 AS reps, 120 AS rest_sec UNION ALL SELECT @tp1 AS template_id, 3 AS day_index, 2 AS order_no, 3 AS exercise_id, 3 AS sets, 6 AS reps, 120 AS rest_sec UNION ALL SELECT @tp1 AS template_id, 3 AS day_index, 3 AS order_no, 9 AS exercise_id, 3 AS sets, 12 AS reps, 60 AS rest_sec UNION ALL
    SELECT @tp1 AS template_id, 4 AS day_index, 1 AS order_no, 7 AS exercise_id, 4 AS sets, 8 AS reps, 90 AS rest_sec  UNION ALL SELECT @tp1 AS template_id, 4 AS day_index, 2 AS order_no, 8 AS exercise_id, 3 AS sets, 15 AS reps, 60 AS rest_sec UNION ALL
    SELECT @tp1 AS template_id, 5 AS day_index, 1 AS order_no, 1 AS exercise_id, 4 AS sets, 8 AS reps, 120 AS rest_sec UNION ALL SELECT @tp1 AS template_id, 5 AS day_index, 2 AS order_no, 5 AS exercise_id, 4 AS sets, 6 AS reps, 180 AS rest_sec UNION ALL SELECT @tp1 AS template_id, 5 AS day_index, 3 AS order_no, 12 AS exercise_id, 3 AS sets, 15 AS reps, 60 AS rest_sec
) AS rows_ WHERE NOT EXISTS (SELECT 1 FROM t_template_item WHERE template_id=@tp1);

-- 2) 张俊杰：增肌·上下肢分化（4 天/周，比五分化更适合上班族）
INSERT INTO t_template (owner_id, name, goal, days_per_week, status, version, published_at)
SELECT 10, '增肌·上下肢分化', 'HYPERTROPHY', 4, 'PUBLISHED', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM t_template WHERE owner_id=10 AND name='增肌·上下肢分化');
SET @tp2 = (SELECT id FROM t_template WHERE owner_id=10 AND name='增肌·上下肢分化' LIMIT 1);
INSERT INTO t_template_item (template_id, day_index, order_no, exercise_id, sets, reps, rest_sec)
SELECT * FROM (
    SELECT @tp2 AS template_id, 1 AS day_index, 1 AS order_no, 1 AS exercise_id, 4 AS sets, 8 AS reps, 120 AS rest_sec UNION ALL SELECT @tp2 AS template_id, 1 AS day_index, 2 AS order_no, 7 AS exercise_id, 4 AS sets, 10 AS reps, 90 AS rest_sec UNION ALL SELECT @tp2 AS template_id, 1 AS day_index, 3 AS order_no, 10 AS exercise_id, 3 AS sets, 12 AS reps, 60 AS rest_sec UNION ALL
    SELECT @tp2 AS template_id, 2 AS day_index, 1 AS order_no, 5 AS exercise_id, 4 AS sets, 8 AS reps, 180 AS rest_sec UNION ALL SELECT @tp2 AS template_id, 2 AS day_index, 2 AS order_no, 6 AS exercise_id, 3 AS sets, 10 AS reps, 120 AS rest_sec UNION ALL SELECT @tp2 AS template_id, 2 AS day_index, 3 AS order_no, 9 AS exercise_id, 3 AS sets, 12 AS reps, 60 AS rest_sec UNION ALL
    SELECT @tp2 AS template_id, 3 AS day_index, 1 AS order_no, 2 AS exercise_id, 4 AS sets, 12 AS reps, 90 AS rest_sec UNION ALL SELECT @tp2 AS template_id, 3 AS day_index, 2 AS order_no, 4 AS exercise_id, 4 AS sets, 8 AS reps, 120 AS rest_sec UNION ALL SELECT @tp2 AS template_id, 3 AS day_index, 3 AS order_no, 11 AS exercise_id, 3 AS sets, 45 AS reps, 60 AS rest_sec UNION ALL
    SELECT @tp2 AS template_id, 4 AS day_index, 1 AS order_no, 8 AS exercise_id, 3 AS sets, 15 AS reps, 60 AS rest_sec  UNION ALL SELECT @tp2 AS template_id, 4 AS day_index, 2 AS order_no, 3 AS exercise_id, 3 AS sets, 6 AS reps, 120 AS rest_sec  UNION ALL SELECT @tp2 AS template_id, 4 AS day_index, 3 AS order_no, 12 AS exercise_id, 3 AS sets, 20 AS reps, 60 AS rest_sec
) AS rows_ WHERE NOT EXISTS (SELECT 1 FROM t_template_item WHERE template_id=@tp2);

-- 3) 刘亮：减脂·HIIT 循环（4 天/周，短休息高组次）
INSERT INTO t_template (owner_id, name, goal, days_per_week, status, version, published_at)
SELECT 11, '减脂·HIIT 循环', 'FAT_LOSS', 4, 'PUBLISHED', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM t_template WHERE owner_id=11 AND name='减脂·HIIT 循环');
SET @tp3 = (SELECT id FROM t_template WHERE owner_id=11 AND name='减脂·HIIT 循环' LIMIT 1);
INSERT INTO t_template_item (template_id, day_index, order_no, exercise_id, sets, reps, rest_sec)
SELECT * FROM (
    SELECT @tp3 AS template_id, 1 AS day_index, 1 AS order_no, 5 AS exercise_id, 4 AS sets, 15 AS reps, 45 AS rest_sec UNION ALL SELECT @tp3 AS template_id, 1 AS day_index, 2 AS order_no, 1 AS exercise_id, 4 AS sets, 15 AS reps, 45 AS rest_sec UNION ALL SELECT @tp3 AS template_id, 1 AS day_index, 3 AS order_no, 11 AS exercise_id, 3 AS sets, 60 AS reps, 45 AS rest_sec UNION ALL SELECT @tp3 AS template_id, 1 AS day_index, 4 AS order_no, 8 AS exercise_id, 3 AS sets, 20 AS reps, 45 AS rest_sec UNION ALL
    SELECT @tp3 AS template_id, 2 AS day_index, 1 AS order_no, 4 AS exercise_id, 4 AS sets, 15 AS reps, 45 AS rest_sec UNION ALL SELECT @tp3 AS template_id, 2 AS day_index, 2 AS order_no, 7 AS exercise_id, 4 AS sets, 15 AS reps, 45 AS rest_sec UNION ALL SELECT @tp3 AS template_id, 2 AS day_index, 3 AS order_no, 12 AS exercise_id, 3 AS sets, 20 AS reps, 45 AS rest_sec UNION ALL SELECT @tp3 AS template_id, 2 AS day_index, 4 AS order_no, 2 AS exercise_id, 3 AS sets, 15 AS reps, 45 AS rest_sec UNION ALL
    SELECT @tp3 AS template_id, 3 AS day_index, 1 AS order_no, 6 AS exercise_id, 4 AS sets, 12 AS reps, 45 AS rest_sec UNION ALL SELECT @tp3 AS template_id, 3 AS day_index, 2 AS order_no, 4 AS exercise_id, 4 AS sets, 15 AS reps, 45 AS rest_sec UNION ALL SELECT @tp3 AS template_id, 3 AS day_index, 3 AS order_no, 8 AS exercise_id, 3 AS sets, 20 AS reps, 45 AS rest_sec UNION ALL SELECT @tp3 AS template_id, 3 AS day_index, 4 AS order_no, 10 AS exercise_id, 3 AS sets, 15 AS reps, 45 AS rest_sec UNION ALL
    SELECT @tp3 AS template_id, 4 AS day_index, 1 AS order_no, 3 AS exercise_id, 4 AS sets, 10 AS reps, 45 AS rest_sec UNION ALL SELECT @tp3 AS template_id, 4 AS day_index, 2 AS order_no, 5 AS exercise_id, 4 AS sets, 12 AS reps, 45 AS rest_sec UNION ALL SELECT @tp3 AS template_id, 4 AS day_index, 3 AS order_no, 9 AS exercise_id, 3 AS sets, 15 AS reps, 45 AS rest_sec  UNION ALL SELECT @tp3 AS template_id, 4 AS day_index, 4 AS order_no, 11 AS exercise_id, 3 AS sets, 60 AS reps, 45 AS rest_sec
) AS rows_ WHERE NOT EXISTS (SELECT 1 FROM t_template_item WHERE template_id=@tp3);

-- 4) 刘亮：减脂·空腹有氧（3 天/周，搭配晨间空腹训练）
INSERT INTO t_template (owner_id, name, goal, days_per_week, status, version, published_at)
SELECT 11, '减脂·空腹有氧', 'FAT_LOSS', 3, 'PUBLISHED', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM t_template WHERE owner_id=11 AND name='减脂·空腹有氧');
SET @tp4 = (SELECT id FROM t_template WHERE owner_id=11 AND name='减脂·空腹有氧' LIMIT 1);
INSERT INTO t_template_item (template_id, day_index, order_no, exercise_id, sets, reps, rest_sec)
SELECT * FROM (
    SELECT @tp4 AS template_id, 1 AS day_index, 1 AS order_no, 5 AS exercise_id, 3 AS sets, 20 AS reps, 30 AS rest_sec  UNION ALL SELECT @tp4 AS template_id, 1 AS day_index, 2 AS order_no, 1 AS exercise_id, 3 AS sets, 20 AS reps, 30 AS rest_sec  UNION ALL SELECT @tp4 AS template_id, 1 AS day_index, 3 AS order_no, 10 AS exercise_id, 3 AS sets, 15 AS reps, 30 AS rest_sec UNION ALL SELECT @tp4 AS template_id, 1 AS day_index, 4 AS order_no, 11 AS exercise_id, 3 AS sets, 90 AS reps, 30 AS rest_sec UNION ALL
    SELECT @tp4 AS template_id, 2 AS day_index, 1 AS order_no, 4 AS exercise_id, 3 AS sets, 15 AS reps, 30 AS rest_sec  UNION ALL SELECT @tp4 AS template_id, 2 AS day_index, 2 AS order_no, 6 AS exercise_id, 3 AS sets, 12 AS reps, 30 AS rest_sec  UNION ALL SELECT @tp4 AS template_id, 2 AS day_index, 3 AS order_no, 7 AS exercise_id, 3 AS sets, 15 AS reps, 30 AS rest_sec UNION ALL SELECT @tp4 AS template_id, 2 AS day_index, 4 AS order_no, 8 AS exercise_id, 3 AS sets, 20 AS reps, 30 AS rest_sec UNION ALL
    SELECT @tp4 AS template_id, 3 AS day_index, 1 AS order_no, 3 AS exercise_id, 3 AS sets, 10 AS reps, 30 AS rest_sec  UNION ALL SELECT @tp4 AS template_id, 3 AS day_index, 2 AS order_no, 9 AS exercise_id, 3 AS sets, 12 AS reps, 30 AS rest_sec  UNION ALL SELECT @tp4 AS template_id, 3 AS day_index, 3 AS order_no, 12 AS exercise_id, 3 AS sets, 20 AS reps, 30 AS rest_sec
) AS rows_ WHERE NOT EXISTS (SELECT 1 FROM t_template_item WHERE template_id=@tp4);

-- 5) 王晋杰：塑形·全身循环（3 天/周，中低强度高重复，注重动作质量）
INSERT INTO t_template (owner_id, name, goal, days_per_week, status, version, published_at)
SELECT 12, '塑形·全身循环', 'TONE', 3, 'PUBLISHED', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM t_template WHERE owner_id=12 AND name='塑形·全身循环');
SET @tp5 = (SELECT id FROM t_template WHERE owner_id=12 AND name='塑形·全身循环' LIMIT 1);
INSERT INTO t_template_item (template_id, day_index, order_no, exercise_id, sets, reps, rest_sec)
SELECT * FROM (
    SELECT @tp5 AS template_id, 1 AS day_index, 1 AS order_no, 5 AS exercise_id, 3 AS sets, 12 AS reps, 60 AS rest_sec  UNION ALL SELECT @tp5 AS template_id, 1 AS day_index, 2 AS order_no, 2 AS exercise_id, 3 AS sets, 15 AS reps, 60 AS rest_sec  UNION ALL SELECT @tp5 AS template_id, 1 AS day_index, 3 AS order_no, 7 AS exercise_id, 3 AS sets, 12 AS reps, 60 AS rest_sec  UNION ALL SELECT @tp5 AS template_id, 1 AS day_index, 4 AS order_no, 11 AS exercise_id, 3 AS sets, 45 AS reps, 60 AS rest_sec  UNION ALL SELECT @tp5 AS template_id, 1 AS day_index, 5 AS order_no, 9 AS exercise_id, 2 AS sets, 15 AS reps, 60 AS rest_sec UNION ALL
    SELECT @tp5 AS template_id, 2 AS day_index, 1 AS order_no, 1 AS exercise_id, 3 AS sets, 12 AS reps, 60 AS rest_sec  UNION ALL SELECT @tp5 AS template_id, 2 AS day_index, 2 AS order_no, 4 AS exercise_id, 3 AS sets, 12 AS reps, 60 AS rest_sec  UNION ALL SELECT @tp5 AS template_id, 2 AS day_index, 3 AS order_no, 8 AS exercise_id, 3 AS sets, 15 AS reps, 60 AS rest_sec  UNION ALL SELECT @tp5 AS template_id, 2 AS day_index, 4 AS order_no, 12 AS exercise_id, 3 AS sets, 20 AS reps, 60 AS rest_sec  UNION ALL SELECT @tp5 AS template_id, 2 AS day_index, 5 AS order_no, 10 AS exercise_id, 2 AS sets, 15 AS reps, 60 AS rest_sec UNION ALL
    SELECT @tp5 AS template_id, 3 AS day_index, 1 AS order_no, 6 AS exercise_id, 3 AS sets, 10 AS reps, 60 AS rest_sec  UNION ALL SELECT @tp5 AS template_id, 3 AS day_index, 2 AS order_no, 3 AS exercise_id, 3 AS sets, 8 AS reps, 60 AS rest_sec   UNION ALL SELECT @tp5 AS template_id, 3 AS day_index, 3 AS order_no, 9 AS exercise_id, 3 AS sets, 15 AS reps, 60 AS rest_sec  UNION ALL SELECT @tp5 AS template_id, 3 AS day_index, 4 AS order_no, 11 AS exercise_id, 3 AS sets, 60 AS reps, 60 AS rest_sec
) AS rows_ WHERE NOT EXISTS (SELECT 1 FROM t_template_item WHERE template_id=@tp5);

-- 6) 王晋杰：新手入门·全身 2 练（2 天/周，低难度轻重量，先动作后进阶）
INSERT INTO t_template (owner_id, name, goal, days_per_week, status, version, published_at)
SELECT 12, '新手入门·全身 2 练', 'TONE', 2, 'PUBLISHED', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM t_template WHERE owner_id=12 AND name='新手入门·全身 2 练');
SET @tp6 = (SELECT id FROM t_template WHERE owner_id=12 AND name='新手入门·全身 2 练' LIMIT 1);
INSERT INTO t_template_item (template_id, day_index, order_no, exercise_id, sets, reps, rest_sec)
SELECT * FROM (
    SELECT @tp6 AS template_id, 1 AS day_index, 1 AS order_no, 1 AS exercise_id, 3 AS sets, 12 AS reps, 90 AS rest_sec  UNION ALL SELECT @tp6 AS template_id, 1 AS day_index, 2 AS order_no, 4 AS exercise_id, 3 AS sets, 12 AS reps, 90 AS rest_sec  UNION ALL SELECT @tp6 AS template_id, 1 AS day_index, 3 AS order_no, 5 AS exercise_id, 3 AS sets, 10 AS reps, 120 AS rest_sec UNION ALL SELECT @tp6 AS template_id, 1 AS day_index, 4 AS order_no, 7 AS exercise_id, 2 AS sets, 12 AS reps, 90 AS rest_sec  UNION ALL
    SELECT @tp6 AS template_id, 2 AS day_index, 1 AS order_no, 3 AS exercise_id, 3 AS sets, 8 AS reps, 90 AS rest_sec   UNION ALL SELECT @tp6 AS template_id, 2 AS day_index, 2 AS order_no, 6 AS exercise_id, 3 AS sets, 10 AS reps, 90 AS rest_sec  UNION ALL SELECT @tp6 AS template_id, 2 AS day_index, 3 AS order_no, 8 AS exercise_id, 3 AS sets, 15 AS reps, 90 AS rest_sec  UNION ALL SELECT @tp6 AS template_id, 2 AS day_index, 4 AS order_no, 11 AS exercise_id, 3 AS sets, 40 AS reps, 90 AS rest_sec
) AS rows_ WHERE NOT EXISTS (SELECT 1 FROM t_template_item WHERE template_id=@tp6);

-- 7) 张俊杰：待审模板（供审核流演示）
INSERT INTO t_template (owner_id, name, goal, days_per_week, status, version)
SELECT 10, '力量举·Peaking 周期（待审）', 'STRENGTH', 3, 'DRAFT', 1
WHERE NOT EXISTS (SELECT 1 FROM t_template WHERE owner_id=10 AND name='力量举·Peaking 周期（待审）');
SET @tp7 = (SELECT id FROM t_template WHERE owner_id=10 AND name='力量举·Peaking 周期（待审）' LIMIT 1);
INSERT INTO t_template_item (template_id, day_index, order_no, exercise_id, sets, reps, rest_sec)
SELECT * FROM (
    SELECT @tp7 AS template_id, 1 AS day_index, 1 AS order_no, 5 AS exercise_id, 6 AS sets, 3 AS reps, 240 AS rest_sec UNION ALL SELECT @tp7 AS template_id, 1 AS day_index, 2 AS order_no, 6 AS exercise_id, 4 AS sets, 6 AS reps, 180 AS rest_sec  UNION ALL SELECT @tp7 AS template_id, 1 AS day_index, 3 AS order_no, 11 AS exercise_id, 3 AS sets, 30 AS reps, 60 AS rest_sec UNION ALL
    SELECT @tp7 AS template_id, 2 AS day_index, 1 AS order_no, 1 AS exercise_id, 5 AS sets, 3 AS reps, 210 AS rest_sec UNION ALL SELECT @tp7 AS template_id, 2 AS day_index, 2 AS order_no, 4 AS exercise_id, 4 AS sets, 6 AS reps, 180 AS rest_sec  UNION ALL SELECT @tp7 AS template_id, 2 AS day_index, 3 AS order_no, 10 AS exercise_id, 3 AS sets, 10 AS reps, 60 AS rest_sec UNION ALL
    SELECT @tp7 AS template_id, 3 AS day_index, 1 AS order_no, 5 AS exercise_id, 3 AS sets, 2 AS reps, 300 AS rest_sec UNION ALL SELECT @tp7 AS template_id, 3 AS day_index, 2 AS order_no, 1 AS exercise_id, 3 AS sets, 2 AS reps, 240 AS rest_sec  UNION ALL SELECT @tp7 AS template_id, 3 AS day_index, 3 AS order_no, 7 AS exercise_id, 3 AS sets, 8 AS reps, 120 AS rest_sec
) AS rows_ WHERE NOT EXISTS (SELECT 1 FROM t_template_item WHERE template_id=@tp7);