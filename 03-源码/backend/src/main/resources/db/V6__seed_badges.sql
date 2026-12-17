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

-- ---------------------------------------------------------------
-- 已获得的徽章：V3 的历史数据是直接写库的，没有经过"训练结束 → 徽章结算"事件，
-- 所以这里按同样的阈值口径补发一部分，避免徽章页空空如也（不影响真实结算逻辑）。
-- 王明宇(1)：练了 30 天，够"第一步/十次/十吨"；
-- 郭宇航(3)：练了 3 年，够"十次/十吨/五十吨/全面覆盖"。
-- ---------------------------------------------------------------
INSERT INTO t_member_badge (member_id, badge_id, earned_at)
SELECT 1, id, DATE_SUB(NOW(), INTERVAL 20 DAY) FROM t_badge WHERE code = 'FIRST_SESSION'
ON DUPLICATE KEY UPDATE earned_at = VALUES(earned_at);
INSERT INTO t_member_badge (member_id, badge_id, earned_at)
SELECT 1, id, DATE_SUB(NOW(), INTERVAL 12 DAY) FROM t_badge WHERE code = 'SESSIONS_10'
ON DUPLICATE KEY UPDATE earned_at = VALUES(earned_at);
INSERT INTO t_member_badge (member_id, badge_id, earned_at)
SELECT 1, id, DATE_SUB(NOW(), INTERVAL 6 DAY) FROM t_badge WHERE code = 'TONNAGE_10T'
ON DUPLICATE KEY UPDATE earned_at = VALUES(earned_at);
INSERT INTO t_member_badge (member_id, badge_id, earned_at)
SELECT 3, id, DATE_SUB(NOW(), INTERVAL 25 DAY) FROM t_badge WHERE code = 'SESSIONS_10'
ON DUPLICATE KEY UPDATE earned_at = VALUES(earned_at);
INSERT INTO t_member_badge (member_id, badge_id, earned_at)
SELECT 3, id, DATE_SUB(NOW(), INTERVAL 18 DAY) FROM t_badge WHERE code = 'TONNAGE_10T'
ON DUPLICATE KEY UPDATE earned_at = VALUES(earned_at);
INSERT INTO t_member_badge (member_id, badge_id, earned_at)
SELECT 3, id, DATE_SUB(NOW(), INTERVAL 9 DAY) FROM t_badge WHERE code = 'TONNAGE_50T'
ON DUPLICATE KEY UPDATE earned_at = VALUES(earned_at);
INSERT INTO t_member_badge (member_id, badge_id, earned_at)
SELECT 3, id, DATE_SUB(NOW(), INTERVAL 3 DAY) FROM t_badge WHERE code = 'MUSCLE_6'
ON DUPLICATE KEY UPDATE earned_at = VALUES(earned_at);
