-- V9：把"已经练过但训练日仍是 PENDING"的历史数据补齐
--
-- 背景：`SessionService.finish()` 之前只把会话置为 FINISHED，没有回写 `t_plan_day.status`。
-- 结果是周报的完成率、计划的完成度长期读成 0（数据看着"没练过"，实际有 19 次完成训练）。
-- 代码侧已修（见 `PlanDayCompletionPort`），这份脚本负责把历史数据补到一致。
--
-- 安全性：只把 PENDING 改成 DONE，且只针对"确实存在 FINISHED 会话"的训练日；
-- SKIPPED 不动（跳过是用户的明确决定，不该被一次补数覆盖）。

UPDATE t_plan_day d
  JOIN t_workout_session s ON s.plan_day_id = d.id AND s.status = 'FINISHED'
   SET d.status = 'DONE'
 WHERE d.status = 'PENDING';