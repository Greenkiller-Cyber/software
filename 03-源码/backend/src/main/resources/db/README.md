# 数据库脚本执行顺序

MySQL 8.0，库名 `fitmate`，字符集 `utf8mb4`。**按 V1 → V13 顺序执行**：

| 顺序 | 文件 | 作用 | 可重复执行 |
|------|------|------|-----------|
| 1 | `V1__init.sql` | 22 张表 + 索引 + 外键（当前结构基线） | 会重建表（慎） |
| 2 | `V2__seed.sql` | 账号 9 个、会员档案、教练资质、授权、12 条动作 | ✅ 幂等 |
| 3 | `V3__demo_history.sql` | 3 位会员各 30 天训练历史 + 日聚合回填（存储过程） | ✅ 幂等 |
| 4 | `V4__seed_template.sql` | 6 套已上架模板 + 1 套待审草稿（含动作清单） | ✅ 幂等 |
| 5 | `V5__seed_pending_template.sql` | 教练 11 的 1 套待审草稿 | ✅ 幂等 |
| 6 | `V6__seed_badges.sql` | 6 条徽章定义 + 7 条会员已得徽章 | ✅ 幂等 |
| 7 | `V7__fix_consume_log_key.sql` | 消费日志唯一键修正（新库自动跳过） | ✅ 幂等 |
| 8 | `V8__coach_comment.sql` | 教练点评表 | 会重建表（慎） |
| 9 | `V9__backfill_plan_day_done.sql` | 回填已练训练日状态 | ✅ 幂等 |
| 10 | `V10__session_note.sql` | 训练笔记表 | 会重建表（慎） |
| 11 | `V11__coach_request.sql` | 带训/答疑申请表 | 会重建表（慎） |
| 12 | `V12__seed_coach_request_note.sql` | 3 条申请 + 2 条笔记 + 2 条点评 | ✅ 幂等 |
| 13 | `V13__template_description.sql` | 模板简介列（新库已由 V1 建好则跳过）+ 回填简介 | ✅ 幂等 |

## 快速执行（PowerShell）

```powershell
$db = "03-源码/backend/src/main/resources/db"
$order = "V1__init.sql","V2__seed.sql","V3__demo_history.sql","V4__seed_template.sql",
         "V5__seed_pending_template.sql","V6__seed_badges.sql","V7__fix_consume_log_key.sql",
         "V8__coach_comment.sql","V9__backfill_plan_day_done.sql","V10__session_note.sql",
         "V11__coach_request.sql","V12__seed_coach_request_note.sql","V13__template_description.sql"
Get-Content "$db/V1__init.sql" -Raw | Out-Null   # 仅演示读文件
foreach ($f in $order) { & mysql -u root -p --default-character-set=utf8mb4 fitmate -e "source $db/$f" }
```

> 重新灌数据会清掉已有会话/笔记等演示数据；`V1`、`V8`、`V10`、`V11` 是建表脚本，若只是重置演示数据，请在空库上执行整套。
> 校验：执行后应有 `t_user` 9 行、`t_template` 8 行（含 2 条 DRAFT）、`t_exercise` 12 行、`t_workout_session` 35 行、`t_set_record` 280 行。