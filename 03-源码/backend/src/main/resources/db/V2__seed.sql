-- =====================================================================
-- V2__seed.sql  演示种子数据
--
-- 目的：答辩演示时统计页、打卡页、教练授权页都有可展示的数据，
--       而不是一堆空表格。三个账号覆盖 MEMBER / COACH / ADMIN 三种角色。
--
-- 演示账号（密码统一为 fitmate123，BCrypt cost=10）：
--   id=1  会员 张伟    13800000001
--   id=2  教练 李强    13800000002（资质 ACTIVE，已获 1 号会员 DETAIL 授权）
--   id=3  管理员       13800000003
--
-- 说明：
--   phone_cipher 为占位密文（AES-GCM 加密逻辑随账号模块落地，见 ADR-005 与 §4.8）；
--   phone_hash = SHA-256("fitmate-demo:" + phone)，用于唯一查询演示，
--   正式实现会换成由 PHONE_HASH_SALT 派生的盐值。
--
-- 可重复执行：所有插入均带显式主键并使用 ON DUPLICATE KEY UPDATE。
-- =====================================================================

-- ---------------------------------------------------------------
-- 1 用户（密码 fitmate123）
-- ---------------------------------------------------------------
INSERT INTO t_user (id, nickname, phone_cipher, phone_hash, password_hash, role, status) VALUES
  (1, '张伟', 'SEED-CIPHER-MEMBER-01', '9aab32699f30b37313c7062bba793778d654311596014c089327fa13a1747533',
   '$2a$10$oGnEwEGFINbtYL5ylW3.C.Tnsy1E2W9oviNWQPCAflihfOum1hC0O', 'MEMBER', 1),
  (2, '李强', 'SEED-CIPHER-COACH-01', 'c03456714834c51b70e1bec0e877944adf8daa921d03561f6ae8b38e53257674',
   '$2a$10$oGnEwEGFINbtYL5ylW3.C.Tnsy1E2W9oviNWQPCAflihfOum1hC0O', 'COACH', 1),
  (3, '管理员', 'SEED-CIPHER-ADMIN-01', '8d3967e2e4e95477da068fac8ddd3979022cd2e836501cfe8f1af53217564e6e',
   '$2a$10$oGnEwEGFINbtYL5ylW3.C.Tnsy1E2W9oviNWQPCAflihfOum1hC0O', 'ADMIN', 1)
ON DUPLICATE KEY UPDATE nickname = VALUES(nickname), role = VALUES(role), status = VALUES(status);

-- ---------------------------------------------------------------
-- 2 会员档案（id=1）：目标增肌、器械全开、对教练默认可见
-- ---------------------------------------------------------------
INSERT INTO t_member_profile (member_id, height_cm, weight_kg, body_fat_pct, training_years, goal, equipment_mask, coach_visible_scope)
VALUES (1, 178.0, 76.5, 18.2, 1.5, 'HYPERTROPHY', 1 | 2 | 4, 'DETAIL')
ON DUPLICATE KEY UPDATE height_cm = VALUES(height_cm), weight_kg = VALUES(weight_kg),
                        training_years = VALUES(training_years), goal = VALUES(goal);

-- ---------------------------------------------------------------
-- 3 教练资质（id=2，已通过审核）
-- ---------------------------------------------------------------
INSERT INTO t_coach (coach_id, real_name, certifications, years, intro, status)
VALUES (2, '李强', 'NSCA-CPT 2023', 5, '专注力量训练与体态调整，带训 300+ 人次', 'ACTIVE')
ON DUPLICATE KEY UPDATE years = VALUES(years), status = VALUES(status);

-- ---------------------------------------------------------------
-- 4 授权关系：1 号会员授权 2 号教练查看明细，2027 年底到期
--    （同一对关系只允许一条 ACTIVE，见 uk_active_pair 生成列索引）
-- ---------------------------------------------------------------
INSERT INTO t_coach_authorization (id, member_id, coach_id, scope, expire_at, status)
VALUES (1, 1, 2, 'DETAIL', '2027-12-31 23:59:59', 'ACTIVE')
ON DUPLICATE KEY UPDATE scope = VALUES(scope), expire_at = VALUES(expire_at), status = VALUES(status);

-- ---------------------------------------------------------------
-- 5 动作库（覆盖 6 个肌群、5 种器械，供筛选演示）
-- ---------------------------------------------------------------
INSERT INTO t_exercise (id, name, muscle_group, equipment, difficulty, tips) VALUES
  (1, '杠铃卧推',   'CHEST',    'BARBELL',    2, '肩胛后缩下沉，杠铃落至乳线，肘约 75 度'),
  (2, '哑铃飞鸟',   'CHEST',    'DUMBBELL',   2, '肘微屈固定，感受胸大肌拉伸，不要耸肩'),
  (3, '引体向上',   'BACK',     'BODYWEIGHT', 3, '先沉肩再发力，全程控制下放，避免摆荡'),
  (4, '杠铃划船',   'BACK',     'BARBELL',    3, '髋铰链主导，背部中立，拉向下腹'),
  (5, '深蹲',       'LEGS',     'BARBELL',    3, '膝盖对准脚尖，蹲至大腿平行或更低'),
  (6, '罗马尼亚硬拉', 'LEGS',   'BARBELL',    3, '屈髋不屈膝，感觉腘绳肌拉伸，背部不弓'),
  (7, '哑铃肩推',   'SHOULDER', 'DUMBBELL',   2, '核心收紧，不要过度挺腰，肘在腕正下方'),
  (8, '侧平举',     'SHOULDER', 'DUMBBELL',   1, '小重量多次数，肩高于肘、肘高于腕'),
  (9, '哑铃弯举',   'ARMS',     'DUMBBELL',   1, '肘部固定于体侧，顶峰收缩一秒'),
  (10, '绳索下压',  'ARMS',     'MACHINE',    1, '肘夹紧体侧，伸肘到底，不要借力'),
  (11, '平板支撑',  'CORE',     'BODYWEIGHT', 1, '臀部不过高，腹部持续收紧，呼吸不憋'),
  (12, '悬垂举腿',  'CORE',     'BODYWEIGHT', 2, '避免摆荡，用腹肌带动骨盆后倾')
ON DUPLICATE KEY UPDATE muscle_group = VALUES(muscle_group), equipment = VALUES(equipment),
                        difficulty = VALUES(difficulty), tips = VALUES(tips);