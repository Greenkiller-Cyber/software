-- =====================================================================
-- V13__template_description.sql
--
-- 为什么加这一列：模板列表原来只有「名字 + 目标 + 每周几天」，
-- 会员面对 6 个模板时无法判断"这个适合我吗"。教练也没地方写"适合谁、练多久"。
-- 一句简介比再加十个字段更有用。
--
-- 幂等：MySQL 8 不支持 ADD COLUMN IF NOT EXISTS，用 information_schema 判断。
-- =====================================================================

SET @has_col := (
    SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE()
       AND table_name = 't_template'
       AND column_name = 'description'
);

SET @ddl := IF(@has_col = 0,
    'ALTER TABLE t_template ADD COLUMN description VARCHAR(255) NULL COMMENT ''模板简介（适合谁、怎么练）'' AFTER name',
    'SELECT ''description 列已存在，跳过''');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 给已有模板补上简介（只填空值，不覆盖人工修改）
UPDATE t_template SET description = '适合想系统增肌的中高级训练者，5 天分化、大重量低次数'
 WHERE description IS NULL AND name = '增肌·五分化';
UPDATE t_template SET description = '适合上班族的 4 天上下肢分化，每次 40–50 分钟'
 WHERE description IS NULL AND name = '增肌·上下肢分化';
UPDATE t_template SET description = '高组次短休息的循环训练，心率维持在中高区间'
 WHERE description IS NULL AND name = '减脂·HIIT 循环';
UPDATE t_template SET description = '晨间空腹低强度有氧，适合体脂偏高、关节负担敏感的人'
 WHERE description IS NULL AND name = '减脂·空腹有氧';
UPDATE t_template SET description = '中等重量高重复，强调动作控制与肌肉线条'
 WHERE description IS NULL AND name = '塑形·全身循环';
UPDATE t_template SET description = '零基础第一套计划，只练复合动作，先学动作再加重量'
 WHERE description IS NULL AND name = '新手入门·全身 2 练';
UPDATE t_template SET description = '力量举比赛前的峰值周期，大重量低次数、长组间休息'
 WHERE description IS NULL AND name = '力量举·Peaking 周期（待审）';
UPDATE t_template SET description = '给久不运动的会员的过渡周：先建立动作模式，再谈强度'
 WHERE description IS NULL AND name = '减脂 · 两周适应（待审）';