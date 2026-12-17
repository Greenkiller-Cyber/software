-- =====================================================================
-- V2__seed.sql  多角色种子数据（2026-12-17 重写）
--
-- 设计意图：
--   之前只有 1 会员 + 1 教练 + 1 管理员，数据太"假"——统计页、教练学员列表、
--   授权面板全是一个人的独角戏。这份种子把"3 个人"改成"3 种角色 × 真实差异"：
--   5 个会员（目标/体型/训练年限不同）、3 个教练（专项不同）、1 个管理员。
--
-- 账号清单（密码统一 fitmate123，BCrypt cost=10）：
--   id=1  会员 王明宇    13800000101  增肌、178/76、1.5 年
--   id=2  会员 张林川    13800000102  减脂、172/85、0.5 年（大体重新手）
--   id=3  会员 郭宇航    13800000103  增肌、183/70、3 年（瘦高老手）
--   id=4  会员 沈杰      13800000104  塑形、165/58、1 年（小体重塑形）
--   id=5  会员 路一家    13800000105  体能、176/73、2 年
--   id=10 教练 张俊杰    13800000201  力量举专项 6 年
--   id=11 教练 刘亮      13800000202  减脂塑形 4 年
--   id=12 教练 王晋杰    13800000203  体能康复 3 年
--   id=20 管理员         13800000301
--
-- phone_hash = SHA-256("fitmate-demo:" + phone)，密码哈希复用现有值。
-- =====================================================================

INSERT INTO t_user (id, nickname, phone_cipher, phone_hash, password_hash, role, status) VALUES
  ( 1,'王明宇','SEED-1','26322f6be3472591c09f9ffc291b1be963bb06098b7f663cae8f56b7e5c9f4ae','$2a$10$oGnEwEGFINbtYL5ylW3.C.Tnsy1E2W9oviNWQPCAflihfOum1hC0O','MEMBER',1),
  ( 2,'张林川','SEED-2','20e66787ff4abf098d48a68704d2b43f2d594ad67b89e23324022c970f653533','$2a$10$oGnEwEGFINbtYL5ylW3.C.Tnsy1E2W9oviNWQPCAflihfOum1hC0O','MEMBER',1),
  ( 3,'郭宇航','SEED-3','fc00390e256ae5b85397c6c1ef2f58b5f1cd4db67b5fdac9fe94145ffcbd2eda','$2a$10$oGnEwEGFINbtYL5ylW3.C.Tnsy1E2W9oviNWQPCAflihfOum1hC0O','MEMBER',1),
  ( 4,'沈杰',  'SEED-4','32f6d96c30fb5e2b0053604ff5b37a2173422a86aa291c98d9a36b5bd6160314','$2a$10$oGnEwEGFINbtYL5ylW3.C.Tnsy1E2W9oviNWQPCAflihfOum1hC0O','MEMBER',1),
  ( 5,'路一家','SEED-5','dc509de82ccb6a8e080ad4a8afbf2f102a5b03082abd9561aa46b35628be5305','$2a$10$oGnEwEGFINbtYL5ylW3.C.Tnsy1E2W9oviNWQPCAflihfOum1hC0O','MEMBER',1),
  (10,'张俊杰','SEED-10','56cb11b9296de73e806f74ca9b0a142e88aef9d1afec875dd1af98bf149605d9',
   '$2a$10$oGnEwEGFINbtYL5ylW3.C.Tnsy1E2W9oviNWQPCAflihfOum1hC0O','COACH',1),
  (11,'刘亮',  'SEED-11','77977ccbe73e25d88a6d0b130d7bab61d9ac0328fad2fadc1877c3e692a7fb08',
   '$2a$10$oGnEwEGFINbtYL5ylW3.C.Tnsy1E2W9oviNWQPCAflihfOum1hC0O','COACH',1),
  (12,'王晋杰','SEED-12','b83f3211172e0c37f36483768d76c313b8ed670506634e75c6d5eb9036826226',
   '$2a$10$oGnEwEGFINbtYL5ylW3.C.Tnsy1E2W9oviNWQPCAflihfOum1hC0O','COACH',1),
  (20,'管理员','SEED-20','8ceda56c9fdead0a9ba5a6a4e54a26f713e36780bdb0b40c3cd4a5fa8f8413a3',
   '$2a$10$oGnEwEGFINbtYL5ylW3.C.Tnsy1E2W9oviNWQPCAflihfOum1hC0O','ADMIN',1)
ON DUPLICATE KEY UPDATE nickname=VALUES(nickname), role=VALUES(role), status=VALUES(status);

-- ---------------------------------------------------------------
-- 会员档案：五人五种体型与目标
-- ---------------------------------------------------------------
INSERT INTO t_member_profile (member_id, height_cm, weight_kg, body_fat_pct, training_years, goal, equipment_mask, coach_visible_scope) VALUES
  (1, 178.0, 76.5, 18.2, 1.5, 'HYPERTROPHY', 1|2|4, 'DETAIL'),
  (2, 172.0, 85.0, 25.0, 0.5, 'FAT_LOSS',    1|2,      'SUMMARY'),
  (3, 183.0, 70.0, 12.0, 3.0, 'HYPERTROPHY', 1|2|4|8, 'DETAIL'),
  (4, 165.0, 58.0, 22.0, 1.0, 'TONE',        1|2,      'DETAIL'),
  (5, 176.0, 73.0, 16.0, 2.0, 'STRENGTH',    1|2|4,    'SUMMARY')
ON DUPLICATE KEY UPDATE height_cm=VALUES(height_cm), weight_kg=VALUES(weight_kg),
                         body_fat_pct=VALUES(body_fat_pct), training_years=VALUES(training_years),
                         goal=VALUES(goal), coach_visible_scope=VALUES(coach_visible_scope);

-- ---------------------------------------------------------------
-- 教练资质：三个教练三种专项（状态 ACTIVE = 已通过审核）
-- ---------------------------------------------------------------
INSERT INTO t_coach (coach_id, real_name, certifications, years, intro, status) VALUES
  (10, '张俊杰', 'NSCA-CPT 2021; 国家二级举重裁判', 6,
   '专注力量举与爆发力训练，指导杠铃深蹲/卧推/硬拉技术，曾带训 3 名省级比赛选手',
   'ACTIVE'),
  (11, '刘亮',   'ACE-CPT 2022; 高级营养师', 4,
   '擅长减脂塑形与饮食周期规划，注重体态评估与代谢适应，帮助会员平均减重 8kg',
   'ACTIVE'),
  (12, '王晋杰', 'NASM-CES 2023; 国家康复治疗师', 3,
   '偏向功能性训练与运动损伤康复，结合 FMS 筛查定制纠正性练习',
   'ACTIVE')
ON DUPLICATE KEY UPDATE years=VALUES(years), intro=VALUES(intro), status=VALUES(status);

-- ---------------------------------------------------------------
-- 授权关系：每位会员至少授权一位与自己目标匹配的教练
-- ---------------------------------------------------------------
INSERT INTO t_coach_authorization (id, member_id, coach_id, scope, expire_at, status) VALUES
  (1, 1, 10, 'DETAIL', '2027-12-31 23:59:59', 'ACTIVE'),  -- 王明宇(增肌) → 张俊杰(力量)
  (2, 1, 12, 'DETAIL', '2027-06-30 23:59:59', 'ACTIVE'),  -- 也授权给王晋杰(康复)
  (3, 2, 11, 'DETAIL', '2027-12-31 23:59:59', 'ACTIVE'),  -- 张林川(减脂) → 刘亮(减脂)
  (4, 3, 10, 'DETAIL', '2027-12-31 23:59:59', 'ACTIVE'),  -- 郭宇航(增肌) → 张俊杰
  (5, 4, 11, 'SUMMARY','2027-08-31 23:59:59','ACTIVE'),   -- 沈杰(塑形) → 刘亮(概要)
  (6, 5, 12, 'DETAIL', '2027-12-31 23:59:59', 'ACTIVE')   -- 路一家(体能) → 王晋杰(功能)
ON DUPLICATE KEY UPDATE scope=VALUES(scope), expire_at=VALUES(expire_at), status=VALUES(status);

-- ---------------------------------------------------------------
-- 动作库（保持 12 个基础动作；管理员可通过界面增删）
-- ---------------------------------------------------------------
INSERT INTO t_exercise (id, name, muscle_group, equipment, difficulty, demo_url, tips) VALUES
  ( 1,'杠铃卧推',  'CHEST',   'BARBELL',   2,NULL,'肩胛后缩下沉，杠铃落至乳线，肘约 75°'),
  ( 2,'哑铃飞鸟',  'CHEST',   'DUMBBELL',  2,NULL,'肘微屈固定，感受胸大肌拉伸，不要耸肩'),
  ( 3,'引体向上',  'BACK',    'BODYWEIGHT',3,NULL,'先沉肩再发力，全程控制下放，避免摆荡'),
  ( 4,'杠铃划船',  'BACK',    'BARBELL',   3,NULL,'髋铰链主导，背部中立，拉向下腹'),
  ( 5,'深蹲',      'LEGS',    'BARBELL',   3,NULL,'膝盖对准脚尖，蹲至大腿平行或更低'),
  ( 6,'罗马尼亚硬拉','LEGS',  'BARBELL',   3,NULL,'屈髋不屈膝，腘绳肌拉伸，背部不弓'),
  ( 7,'哑铃肩推',  'SHOULDER','DUMBBELL',  2,NULL,'核心收紧，不要过度挺腰，肘在腕正下方'),
  ( 8,'侧平举',    'SHOULDER','DUMBBELL',  1,NULL,'小重量多次数，肩高于肘、肘高于腕'),
  ( 9,'哑铃弯举',  'ARMS',    'DUMBBELL',  1,NULL,'肘固定于体侧，顶峰收缩一秒'),
  (10,'绳索下压',  'ARMS',    'MACHINE',   1,NULL,'肘夹紧体侧，伸肘到底，不借力'),
  (11,'平板支撑',  'CORE',    'BODYWEIGHT',1,NULL,'臀部不过高，腹持续收紧，呼吸不憋'),
  (12,'悬垂举腿',  'CORE',    'BODYWEIGHT',2,NULL,'避免摆荡，用腹肌带动骨盆后倾')
ON DUPLICATE KEY UPDATE muscle_group=VALUES(muscle_group), tips=VALUES(tips);