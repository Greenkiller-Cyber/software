-- =====================================================================
-- V3__demo_history.sql  历史演示数据（每个会员 30 天）
--
-- 为什么需要：答辩要看"容量趋势图"，只有 1–2 天的数据画出来是一条孤零零的柱子，
-- 看不出趋势。本脚本按「隔天训练、周日休息」造 30 天历史，并**用真实聚合逻辑**
-- 回填 t_daily_stat，保证图表数据与明细表口径一致（不会出现"图上的数对不上明细"）。
--
-- 2026-12-17 改版：原来只给 1 个会员造数据，统计页看起来像"系统只有一个人在用"。
-- 现在按三个人各自的训练习惯分别生成 —— 重量、节奏、动作组合都不同：
--   王明宇(1)：隔天练，卧推 60 起步、深蹲 80 起步（下肢强）
--   郭宇航(3)：隔天练，卧推 70 起步、深蹲 75 起步（上肢强，练了 3 年）
--   张林川(2)：每三天练一次，重量轻、次数高（减脂新手，刚开始）
--
-- 与 V2__seed.sql 的关系：
--   V2 提供账号、动作、授权这类"静态基础数据"；
--   V3 提供训练明细这类"会随时间增长的事实数据"。
--
-- 幂等：每个会员用自己的 client_token 前缀判重，已存在则跳过。
-- =====================================================================

DROP PROCEDURE IF EXISTS sp_seed_demo_history;

DELIMITER $$

CREATE PROCEDURE sp_seed_demo_history(
    IN p_member_id BIGINT,
    IN p_prefix VARCHAR(24),
    IN p_days INT,
    IN p_step INT,
    IN p_base_bench DECIMAL(6,2),
    IN p_base_squat DECIMAL(6,2),
    IN p_reps INT
)
BEGIN
    DECLARE i INT DEFAULT 0;
    DECLARE d DATE;
    DECLARE sid BIGINT;
    DECLARE existing INT DEFAULT 0;
    DECLARE bench_w DECIMAL(6,2);
    DECLARE squat_w DECIMAL(6,2);

    SELECT COUNT(*) INTO existing FROM t_set_record WHERE client_token LIKE CONCAT(p_prefix, '%');

    IF existing > 0 THEN
        SELECT CONCAT('演示历史数据已存在（', p_prefix, '），跳过') AS msg;
    ELSE
        WHILE i < p_days DO
            SET d = DATE_SUB(CURDATE(), INTERVAL i DAY);
            -- 按各自的训练频率排课；周日（DAYOFWEEK=1）固定休息
            IF MOD(i, p_step) = 0 AND DAYOFWEEK(d) <> 1 THEN
                -- 负重随周数缓慢递增，模拟线性进步
                SET bench_w = p_base_bench + FLOOR(i / 7) * 2.5;
                SET squat_w = p_base_squat + FLOOR(i / 7) * 5;

                INSERT INTO t_workout_session (member_id, started_at, finished_at, duration_sec, status)
                VALUES (p_member_id, TIMESTAMP(d, '19:00:00'), TIMESTAMP(d, '20:05:00'),
                        3600 + (i % 3) * 300, 'FINISHED');
                SET sid = LAST_INSERT_ID();

                INSERT INTO t_set_record
                    (session_id, exercise_id, set_index, weight_kg, reps, rpe, client_token, created_at)
                VALUES
                    (sid, 1,  1, bench_w,          p_reps,     8, CONCAT(p_prefix, d, '-b1'), TIMESTAMP(d, '19:06:00')),
                    (sid, 1,  2, bench_w,          p_reps,     9, CONCAT(p_prefix, d, '-b2'), TIMESTAMP(d, '19:10:00')),
                    (sid, 1,  3, bench_w - 5,      p_reps,     8, CONCAT(p_prefix, d, '-b3'), TIMESTAMP(d, '19:14:00')),
                    (sid, 5,  1, squat_w,          p_reps - 2, 8, CONCAT(p_prefix, d, '-s1'), TIMESTAMP(d, '19:25:00')),
                    (sid, 5,  2, squat_w,          p_reps - 2, 9, CONCAT(p_prefix, d, '-s2'), TIMESTAMP(d, '19:31:00')),
                    (sid, 7,  1, 20,               10,         7, CONCAT(p_prefix, d, '-p1'), TIMESTAMP(d, '19:42:00')),
                    (sid, 9,  1, 15,               12,         7, CONCAT(p_prefix, d, '-c1'), TIMESTAMP(d, '19:50:00')),
                    (sid, 11, 1, 0,                60,         6, CONCAT(p_prefix, d, '-k1'), TIMESTAMP(d, '19:58:00'));
            END IF;
            SET i = i + 1;
        END WHILE;

        -- 用与生产一致的聚合口径回填日统计：容量 = Σ(重量 × 次数)
        DELETE FROM t_daily_stat WHERE member_id = p_member_id;

        INSERT INTO t_daily_stat (member_id, stat_date, tonnage, sets, sessions, duration_sec)
        SELECT s.member_id,
               DATE(s.started_at)            AS stat_date,
               SUM(r.weight_kg * r.reps)     AS tonnage,
               COUNT(*)                      AS sets,
               COUNT(DISTINCT s.id)          AS sessions,
               0                             AS duration_sec
        FROM t_workout_session s
                 JOIN t_set_record r ON r.session_id = s.id
        WHERE s.status = 'FINISHED' AND s.member_id = p_member_id
        GROUP BY s.member_id, DATE(s.started_at);

        -- 时长按"每天每会话只计一次"单独回填，避免被组次行数放大
        UPDATE t_daily_stat ds
            JOIN (SELECT member_id,
                         DATE(started_at)               AS d,
                         SUM(COALESCE(duration_sec, 0)) AS dur
                  FROM t_workout_session
                  WHERE status = 'FINISHED' AND member_id = p_member_id
                  GROUP BY member_id, DATE(started_at)) agg
            ON agg.member_id = ds.member_id AND agg.d = ds.stat_date
        SET ds.duration_sec = agg.dur;

        SELECT COUNT(*) AS 生成天数, SUM(sets) AS 总组数, SUM(tonnage) AS 总容量
        FROM t_daily_stat WHERE member_id = p_member_id;
    END IF;
END$$

DELIMITER ;

-- 王明宇：增肌，隔天练，下肢强
CALL sp_seed_demo_history(1, 'demo-hist-m1-', 30, 2, 60.00, 80.00, 8);

-- 郭宇航：增肌老手，隔天练，上肢强
CALL sp_seed_demo_history(3, 'demo-hist-m3-', 30, 2, 70.00, 75.00, 8);

-- 张林川：减脂新手，每三天练一次，轻重量多次数
CALL sp_seed_demo_history(2, 'demo-hist-m2-', 30, 3, 40.00, 50.00, 15);

DROP PROCEDURE IF EXISTS sp_seed_demo_history;