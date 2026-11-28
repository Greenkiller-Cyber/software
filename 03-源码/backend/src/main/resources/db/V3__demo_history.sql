-- =====================================================================
-- V3__demo_history.sql  历史演示数据（30 天）
--
-- 为什么需要：答辩要展示"容量趋势图"，只有 1–2 天的数据画出来是一条孤零零的柱子，
-- 看不出趋势。本脚本按「隔天训练、周日休息」造 30 天历史，并**用真实聚合逻辑**
-- 回填 t_daily_stat，保证图表数据与明细表口径一致（不会出现"图上的数对不上明细"）。
--
-- 与 V2__seed.sql 的关系：
--   V2 提供账号、动作、授权这类"静态基础数据"；
--   V3 提供训练明细这类"会随时间增长的事实数据"。
--
-- 幂等：若已存在 demo-hist- 前缀的组次记录，则整体跳过，不会重复插。
-- 重跑方式：先删除 t_set_record 中 client_token LIKE 'demo-hist-%' 的行，再执行本脚本。
--
-- 执行（含中文，避免控制台代码页问题）：
--   mysql -u fitmate -pfitmate fitmate --default-character-set=utf8mb4 \
--         -e "source <绝对路径>/V3__demo_history.sql"
-- =====================================================================

DROP PROCEDURE IF EXISTS sp_seed_demo_history;

DELIMITER $$

CREATE PROCEDURE sp_seed_demo_history(IN days INT)
BEGIN
    DECLARE i INT DEFAULT 0;
    DECLARE d DATE;
    DECLARE sid BIGINT;
    DECLARE existing INT DEFAULT 0;
    DECLARE base_bench DECIMAL(6,2);
    DECLARE base_squat DECIMAL(6,2);

    SELECT COUNT(*) INTO existing FROM t_set_record WHERE client_token LIKE 'demo-hist-%';

    IF existing > 0 THEN
        SELECT '演示历史数据已存在，跳过本次执行' AS msg;
    ELSE
        WHILE i < days DO
            SET d = DATE_SUB(CURDATE(), INTERVAL i DAY);
            -- 隔天训练；周日（DAYOFWEEK=1）固定休息
            IF MOD(i, 2) = 0 AND DAYOFWEEK(d) <> 1 THEN
                -- 负重随周数缓慢递增，模拟线性进步
                SET base_bench = 60 + FLOOR(i / 7) * 2.5;
                SET base_squat = 80 + FLOOR(i / 7) * 5;

                INSERT INTO t_workout_session (member_id, started_at, finished_at, duration_sec, status)
                VALUES (1, TIMESTAMP(d, '19:00:00'), TIMESTAMP(d, '20:05:00'),
                        3600 + (i % 3) * 300, 'FINISHED');
                SET sid = LAST_INSERT_ID();

                INSERT INTO t_set_record
                    (session_id, exercise_id, set_index, weight_kg, reps, rpe, client_token, created_at)
                VALUES
                    (sid, 1,  1, base_bench,         8, 8, CONCAT('demo-hist-', d, '-b1'), TIMESTAMP(d, '19:06:00')),
                    (sid, 1,  2, base_bench,         8, 9, CONCAT('demo-hist-', d, '-b2'), TIMESTAMP(d, '19:10:00')),
                    (sid, 1,  3, base_bench - 5,     8, 8, CONCAT('demo-hist-', d, '-b3'), TIMESTAMP(d, '19:14:00')),
                    (sid, 5,  1, base_squat,         6, 8, CONCAT('demo-hist-', d, '-s1'), TIMESTAMP(d, '19:25:00')),
                    (sid, 5,  2, base_squat,         6, 9, CONCAT('demo-hist-', d, '-s2'), TIMESTAMP(d, '19:31:00')),
                    (sid, 7,  1, 20,                10, 7, CONCAT('demo-hist-', d, '-p1'), TIMESTAMP(d, '19:42:00')),
                    (sid, 9,  1, 15,                12, 7, CONCAT('demo-hist-', d, '-c1'), TIMESTAMP(d, '19:50:00')),
                    (sid, 11, 1, 0,                 60, 6, CONCAT('demo-hist-', d, '-k1'), TIMESTAMP(d, '19:58:00'));
            END IF;
            SET i = i + 1;
        END WHILE;

        -- 用与生产一致的聚合口径回填日统计：容量 = Σ(重量 × 次数)
        DELETE FROM t_daily_stat WHERE member_id = 1;

        INSERT INTO t_daily_stat (member_id, stat_date, tonnage, sets, sessions, duration_sec)
        SELECT s.member_id,
               DATE(s.started_at)            AS stat_date,
               SUM(r.weight_kg * r.reps)     AS tonnage,
               COUNT(*)                      AS sets,
               COUNT(DISTINCT s.id)          AS sessions,
               0                             AS duration_sec
        FROM t_workout_session s
                 JOIN t_set_record r ON r.session_id = s.id
        WHERE s.status = 'FINISHED'
        GROUP BY s.member_id, DATE(s.started_at);

        -- 时长按"每天每会话只计一次"单独回填，避免被组次行数放大
        UPDATE t_daily_stat ds
            JOIN (SELECT member_id,
                         DATE(started_at)          AS d,
                         SUM(COALESCE(duration_sec, 0)) AS dur
                  FROM t_workout_session
                  WHERE status = 'FINISHED'
                  GROUP BY member_id, DATE(started_at)) agg
            ON agg.member_id = ds.member_id AND agg.d = ds.stat_date
        SET ds.duration_sec = agg.dur;

        SELECT COUNT(*) AS 生成天数, SUM(sets) AS 总组数, SUM(tonnage) AS 总容量
        FROM t_daily_stat WHERE member_id = 1;
    END IF;
END$$

DELIMITER ;

CALL sp_seed_demo_history(30);

DROP PROCEDURE IF EXISTS sp_seed_demo_history;