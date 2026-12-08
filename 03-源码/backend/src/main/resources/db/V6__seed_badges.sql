-- ---------------------------------------------------------------
-- V6 徽章定义种子（FR-27）
--
-- 只放文案：阈值在代码里（stats/domain/BadgeRule.java），
-- 因为"改阈值 = 改行为"，应该走代码评审与单测，而不是改数据库。
-- ---------------------------------------------------------------
INSERT INTO t_badge (code, name, condition_desc, icon_url) VALUES
('FIRST_SESSION', '第一步',     '完成第一次训练',              NULL),
('SESSIONS_10',   '十次打卡',   '累计完成 10 次训练',          NULL),
('TONNAGE_10T',   '十吨俱乐部', '累计训练容量达到 10,000 kg',   NULL),
('TONNAGE_50T',   '五十吨',     '累计训练容量达到 50,000 kg',   NULL),
('STREAK_7',      '连续七天',   '连续 7 天完成训练',           NULL),
('MUSCLE_6',      '全面覆盖',   '训练覆盖全部 6 个肌群',        NULL)
ON DUPLICATE KEY UPDATE name = VALUES(name), condition_desc = VALUES(condition_desc);