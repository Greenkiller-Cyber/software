-- ---------------------------------------------------------------
-- V7 消费幂等表：唯一键从 (event_id) 改为 (event_id, consumer)
--
-- 背景：V1 早期版本只做了 uk_event_id，等于"一个事件全局只能被消费一次"。
-- 最初只有一个消费者时看不出来；加上"会话结束 → ① 训练通知 ② 徽章结算"之后，
-- 第二个消费者永远插不进消费日志，徽章一次也发不出来。
--
-- 文档（§4 数据字典 / §6.5）一直写的是 (event_id, consumer) 唯一 —— 是 DDL 落后于设计。
-- V1 现在已经直接建成 (event_id, consumer)，所以本脚本改成"幂等修正"：
-- 全新的库跑这里什么都不做，老库跑这里才动结构。
-- ---------------------------------------------------------------

-- 1) 老库上才存在的单列唯一键
SET @has_old := (
    SELECT COUNT(*) FROM information_schema.statistics
     WHERE table_schema = DATABASE()
       AND table_name = 't_event_consume_log'
       AND index_name = 'uk_event_id'
);
SET @sql1 := IF(@has_old > 0, 'ALTER TABLE t_event_consume_log DROP INDEX uk_event_id', 'DO 0');
PREPARE s1 FROM @sql1;
EXECUTE s1;
DEALLOCATE PREPARE s1;

-- 2) 复合唯一键
SET @has_new := (
    SELECT COUNT(*) FROM information_schema.statistics
     WHERE table_schema = DATABASE()
       AND table_name = 't_event_consume_log'
       AND index_name = 'uk_event_consumer'
);
SET @sql2 := IF(@has_new = 0,
    'ALTER TABLE t_event_consume_log ADD UNIQUE KEY uk_event_consumer (event_id, consumer)',
    'DO 0');
PREPARE s2 FROM @sql2;
EXECUTE s2;
DEALLOCATE PREPARE s2;