-- =====================================================================
-- FitMate 训练计划与执行管理  —— 演示种子数据：带训/答疑申请 + 训练笔记
-- 版本：V12
-- 说明：FR-20（申请）与 FR-16（笔记）是最后补的两个功能，V2/V3 里没有它们的
--       演示数据，导致"教练收件箱"和"训练笔记"在演示时是空表 —— 空表讲不清
--       "四态状态机"和"1:1 覆盖写"这两个设计点。
--
--       三条申请刻意覆盖三种状态：
--         1) COMPLETED —— 有教练回复，用来讲"完成必须写回复"；
--         2) ACCEPTED  —— 已接单未完成，用来讲"接单后还能被学员撤回"；
--         3) PENDING   —— 待接单，用来现场演示「接单 → 完成」的完整流转。
--
--       所有插入都带 NOT EXISTS 保护，重复执行不会产生重复行。
-- 执行：mysql -u root -p fitmate < V12__seed_coach_request_note.sql
-- =====================================================================

-- ---------------------------------------------------------------
-- 1. 带训 / 答疑申请（表 4-15）
-- ---------------------------------------------------------------
INSERT INTO t_coach_request
    (member_id, coach_id, type, title, content, preferred_date, status, reply, decided_at, finished_at, created_at, updated_at)
SELECT 1, 10, 'QA', '深蹲到底时膝盖有响声，要不要换动作？',
       '空杆下蹲到最低点右膝会「咔」一声，不疼。需要换动作还是先降深度？',
       NULL, 'COMPLETED',
       '不疼的弹响多数是髌骨轨迹问题。先做两周箱式深蹲（箱高与膝同高），每次下蹲停顿 1 秒，重量降到 60kg；还响就拍个侧面视频给我。',
       DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY),
       DATE_SUB(NOW(), INTERVAL 4 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY)
WHERE NOT EXISTS (
    SELECT 1 FROM t_coach_request WHERE member_id = 1 AND title = '深蹲到底时膝盖有响声，要不要换动作？'
);

INSERT INTO t_coach_request
    (member_id, coach_id, type, title, content, preferred_date, status, reply, decided_at, finished_at, created_at, updated_at)
SELECT 1, 10, 'TRAINING', '想约一次硬拉带练',
       '自己练硬拉总是腰先累，想起步那一下找不准，想当面看一次。',
       DATE_ADD(CURDATE(), INTERVAL 4 DAY), 'ACCEPTED', NULL,
       DATE_SUB(NOW(), INTERVAL 1 DAY), NULL,
       DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY)
WHERE NOT EXISTS (
    SELECT 1 FROM t_coach_request WHERE member_id = 1 AND title = '想约一次硬拉带练'
);

INSERT INTO t_coach_request
    (member_id, coach_id, type, title, content, preferred_date, status, reply, decided_at, finished_at, created_at, updated_at)
SELECT 1, 10, 'QA', '一周四练的计划是不是排太满？',
       '现在胸背腿肩四天连排，第三天开始就没力气了，要不要改成隔天练？',
       NULL, 'PENDING', NULL, NULL, NULL,
       DATE_SUB(NOW(), INTERVAL 6 HOUR), DATE_SUB(NOW(), INTERVAL 6 HOUR)
WHERE NOT EXISTS (
    SELECT 1 FROM t_coach_request WHERE member_id = 1 AND title = '一周四练的计划是不是排太满？'
);

-- ---------------------------------------------------------------
-- 2. 训练笔记（表 4-13）：给最近两次已完成的训练各补一条文字笔记
--
--    只写 note 不写 photo_urls —— 照片是二进制文件，种子脚本不该伪造 URL
--    （伪造的 URL 会让前端渲染出裂图，比没有更糟）。
--
--    整段只在「该学员一条笔记都没有」时执行：否则每跑一次都会给更早的
--    训练补上笔记，越跑越多 —— 校验幂等不能只看唯一键，还要看"补的是不是同一批行"。
-- ---------------------------------------------------------------
INSERT INTO t_session_note (session_id, member_id, note, photo_urls, created_at, updated_at)
SELECT s.id, s.member_id,
       CASE WHEN s.id % 2 = 0
            THEN '今天状态不错，深蹲加到 100kg 还能控制住速度。'
            ELSE '最后一组力竭，下周同动作减 5kg 再来。' END,
       NULL, s.finished_at, s.finished_at
FROM t_workout_session s
WHERE s.member_id = 1
  AND s.status = 'FINISHED'
  AND NOT EXISTS (SELECT 1 FROM t_session_note n WHERE n.member_id = 1)
ORDER BY s.finished_at DESC
LIMIT 2;

-- ---------------------------------------------------------------
-- 3. 教练点评（FR-19）：给最近一次训练补两条点评
--
--    t_coach_comment 上有 (coach_id, target_type, target_id) 唯一键，
--    所以这里只在「该学员还没有任何点评」时插入，重复执行不会撞唯一键。
--    点评必须挂在具体对象上（这次训练 / 这条计划），而不是挂在人身上 ——
--    挂在人身上会产生"这条点评指的是哪次训练"的歧义。
-- ---------------------------------------------------------------
INSERT INTO t_coach_comment
    (coach_id, member_id, target_type, target_id, rating, content, created_at, updated_at)
SELECT 10, 1, 'SESSION', s.id, 4,
       '卧推第三组开始肘部外展，落点偏高。下次降 5kg，把肩胛后缩做足，出杠后再找落点。',
       DATE_ADD(s.finished_at, INTERVAL 2 HOUR), DATE_ADD(s.finished_at, INTERVAL 2 HOUR)
FROM t_workout_session s
WHERE s.member_id = 1 AND s.status = 'FINISHED'
  AND NOT EXISTS (SELECT 1 FROM t_coach_comment c WHERE c.member_id = 1)
ORDER BY s.finished_at DESC
LIMIT 1;

INSERT INTO t_coach_comment
    (coach_id, member_id, target_type, target_id, rating, content, created_at, updated_at)
SELECT 10, 3, 'SESSION', s.id, 5,
       '深蹲 90kg×6 全程节奏稳定，幅度也够。可以开始加一个 back-off 组，把容量补到 5 组。',
       DATE_ADD(s.finished_at, INTERVAL 3 HOUR), DATE_ADD(s.finished_at, INTERVAL 3 HOUR)
FROM t_workout_session s
WHERE s.member_id = 3 AND s.status = 'FINISHED'
  AND NOT EXISTS (SELECT 1 FROM t_coach_comment c WHERE c.member_id = 3)
ORDER BY s.finished_at DESC
LIMIT 1;
