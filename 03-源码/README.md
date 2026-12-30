# 03 源码

> 任务书第六章：必须真实前后端分离 + 真实持久化；README 必须让人 **10 分钟内跑起来**。

## 结构

```
03-源码/
├── backend/                       # Spring Boot 单体，四层架构
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/fitmate/
│       │   ├── common/            # 统一响应、错误码、异常处理、健康检查
│       │   │   ├── event/         # 事件分发（本地 / RabbitMQ 两种实现）
│       │   │   ├── outbox/        # 本地消息表 + 中继器
│       │   │   └── security/      # JWT、拦截器、手机号哈希/加密、BCrypt
│       │   ├── account/           # ① 账号：登录、注册、当前用户、档案
│       │   ├── exercise/          # ② 动作库（四层完整落地的样板模块）
│       │   ├── plan/              # ③ 训练计划：生成 / 快照 / 放弃
│       │   ├── execution/         # ④ 训练执行：会话、组次、打卡写路径
│       │   ├── coach/             # ⑤ 教练服务：授权授予与收回、学员列表与摘要
│       │   ├── stats/             # ⑥ 统计：幂等消费 → 日聚合 → 查询 → 周报
│       │   ├── notify/            # ⑦ 通知：消息中心、会话结束通知、每日提醒
│       │   └── admin/             # ⑧ 平台管理：审核工单、审核决策、运营看板
│       ├── resources/
│       │   ├── application.yml    # 配置，敏感项走环境变量
│       │   └── db/
│       │       ├── V1__init.sql        # 建表（与说明书 §4.2 数据字典 1:1）
│       │       ├── V2__seed.sql        # 账号/动作/授权等基础演示数据
│       │       ├── V3__demo_history.sql # 30 天训练明细 + 回填日统计
│       │       ├── V4__seed_template.sql # 两套已上架模板
│       │       ├── V5__seed_pending_template.sql # 一条待审草稿（演示审核流用）
│       │       ├── V6__seed_badges.sql   # 6 枚徽章定义
│       │       ├── V7__fix_consume_log_key.sql # 幂等表唯一键修正
│       │       ├── V8__coach_comment.sql # 教练点评（FR-19）
│       │       ├── V9__backfill_plan_day_done.sql # 回填已完成训练日的状态
│       │       ├── V10__session_note.sql # 训练笔记与照片（FR-16）
│       │       ├── V11__coach_request.sql # 带训/答疑申请（FR-20）
│       │       ├── V12__seed_coach_request_note.sql # 申请与笔记的演示数据
│       │       └── V13__template_description.sql # 模板描述字段
├── frontend/                      # Vue 3 + Vite：12 个页面（会员 / 教练 / 管理员）
│   ├── src/api/                   # axios 封装与接口函数
│   ├── src/stores/                # Pinia（认证状态）
│   ├── src/router/                # 路由与登录守卫
│   ├── src/views/                 # 12 个页面（登录/概览/计划/打卡/动作库/消息/我的学员/周报/徽章/我的教练/我的模板/后台）
│   └── src/components/            # ECharts 封装
├── deploy/                        # 云服务器部署：nginx.conf、systemd 单元、deploy.sh、push.ps1、env.example
├── build-release.ps1              # 一条命令打发布包（jar + dist + db + deploy）
├── scripts/smoke-test.py          # 端到端冒烟：真打 HTTP 跑 18 条主流程
├── docs/api/openapi.yaml          # 接口契约
└── docker-compose.yml             # 可选：本地起 MySQL（Redis/MQ 段为模板，本期未启用）
```

## 启动指南

> 定稿前必须验证：**在一台干净机器上按本文档能在 10 分钟内启动成功**。

### 1 环境要求

| 依赖 | 版本 | 说明 |
|------|------|------|
| JDK | 21（LTS） | 编译与运行；本机验证版本 21.0.10 |
| Maven | 3.9+ | 构建；也可用 IDE 内置 |
| MySQL | 8.0 | 主库，字符集 utf8mb4 |
| Redis | 7 | 缓存（可选，缺失时统计降级查库） |
| RabbitMQ | 3.12 | 异步聚合（可选，缺失时退化为同步） |
| Node.js + npm | 18+（本机 24.14.0）/ npm 10+ | 前端构建；npm 源已配 npmmirror |

### 2 启动步骤

```bash
# 1. 准备环境变量（禁止把 .env 提交入库）
cp .env.example .env

# 2. 启动数据库（Redis / RabbitMQ 本期不启用，无需安装）
#    Windows：MySQL 装成服务后默认自启，检查一下即可
sc query MySQL80            # 或 net start MySQL80
#    可选：用容器起一个 MySQL（不装本机服务时）
#    docker compose up -d mysql

# 3. 建库与建表（首次）
mysql -u root -p -e "CREATE DATABASE fitmate DEFAULT CHARSET utf8mb4;"
mysql -u root -p fitmate < backend/src/main/resources/db/V1__init.sql

# 3.5 演示数据（答辩必做：否则统计页全是空图）
mysql -u root -p fitmate < backend/src/main/resources/db/V2__seed.sql
# 3.6 历史演示数据（30 天训练明细 + 回填日统计，让趋势图有形状）
mysql -u root -p fitmate < backend/src/main/resources/db/V3__demo_history.sql
# 3.7 训练模板（计划模块需要已发布模板才能生成计划）
mysql -u root -p fitmate < backend/src/main/resources/db/V4__seed_template.sql
# 3.8 一条待审草稿（演示"提交审核 → 驳回 → 重提 → 通过"用）
mysql -u root -p fitmate < backend/src/main/resources/db/V5__seed_pending_template.sql
# 3.9 徽章定义 + 增量表（点评 / 笔记 / 申请）+ 它们的演示数据
mysql -u root -p fitmate < backend/src/main/resources/db/V6__seed_badges.sql
mysql -u root -p fitmate < backend/src/main/resources/db/V8__coach_comment.sql
mysql -u root -p fitmate < backend/src/main/resources/db/V10__session_note.sql
mysql -u root -p fitmate < backend/src/main/resources/db/V11__coach_request.sql
mysql -u root -p fitmate < backend/src/main/resources/db/V12__seed_coach_request_note.sql
#     V7 / V9 是修正与回填脚本，V1 建表后已由 V1 的最终形态覆盖，全新库无需单独执行

# 若中文被控制台代码页弄乱（报 Data too long / 乱码），改用 source + 显式字符集：
#   mysql -u root -p fitmate --default-character-set=utf8mb4 -e "source <绝对路径>/V2__seed.sql"

# 4. 启动后端
cd backend
mvn spring-boot:run -Dspring-boot.run.arguments=--server.port=9080
# 或：mvn package && java -jar target/fitmate-backend-0.1.0-SNAPSHOT.jar --server.port=9080

# 5. 启动前端（另开一个终端）
cd frontend
npm install          # 首次
npm run dev          # http://localhost:5173，/api 代理到 9080（vite.config.ts 默认；可覆盖）
```

> 环境变量（`application.yml` 中已给出默认值，可用同名环境变量覆盖）：
> `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` / `SERVER_PORT`

> **端口坑（实测）**：Windows 保留端口段 **8047–8146** 被系统占用，`8080` 起不来时会报
> `Permission denied` 而不是"端口被占用"。本项目在本机一律用 **9080**：
> 后端启动加 `--server.port=9080`，前端 `vite.config.ts` 的 `/api` 代理默认已指向
> `http://127.0.0.1:9080`（其他端口仍可用 `VITE_PROXY_TARGET` 覆盖）。
> 另外前端 dev server 绑定的是 IPv6 回环，**用 `http://localhost:5173` 打开**，不要用 `127.0.0.1`。
> 若 5173 本机也落在 Windows 保留端口段（报 `EACCES: permission denied`），临时换端口：
> `npm run dev -- --port 5288`（后端 9080 不变）。

### 3 验证

**先跑一遍冒烟，再看下表**（一条命令走完 18 条主流程，30 秒内出结论）：

```bash
python scripts/smoke-test.py                       # 默认 http://127.0.0.1:9080
python scripts/smoke-test.py --base http://主机:9080
```

输出每行 `[PASS]` / `[FAIL]` 加关键字段值，末行汇总 `18/18 通过`。
它比单元测试多覆盖一层：**注解、拦截器、JSON 序列化、数据库约束** ——
这些在 JUnit 里全是绿的，只有打真接口才会暴露（例如漏了 `@RequestParam`、
或者 DTO 字段名与前端对不上）。

| 项 | 地址 | 预期 |
|----|------|------|
| 后端健康检查 | `http://localhost:9080/api/v1/health` | `{"code":0,"data":{"status":"UP",...}}` |
| 登录 | `POST /api/v1/auth/login` | 返回 `token`（见下方测试账号） |
| 当前用户 | `GET /api/v1/auth/me` | 需 `Authorization: Bearer <token>` |
| 动作列表 | `http://localhost:9080/api/v1/exercises` | 需令牌，返回动作数组 |
| 开始训练 | `POST /api/v1/sessions` | 需令牌；返回会话 ID 与 ONGOING |
| 记录一组 | `POST /api/v1/sessions/{id}/sets` | 需 `clientToken`；重复提交返回 `duplicated=true` |
| 容量曲线 | `GET /api/v1/stats/tonnage?from=&to=` | 返回每日容量与总组数 |
| 生成计划 | `POST /api/v1/plans` | 4 周 × 每周 N 练；已有 ACTIVE 计划时 409 |
| 当前计划 | `GET /api/v1/plans/current` | 训练日 + 日期 + 动作（来自生成时快照） |
| 模板列表 | `GET /api/v1/templates` | 已发布模板 |
| 放弃计划 | `POST /api/v1/plans/{id}/abandon` | 仅自己的 ACTIVE 计划；越权 403 |
| 授权教练 | `POST /api/v1/coach/authorizations` | 仅 MEMBER；默认 SUMMARY、90 天；重复授权 409 |
| 收回授权 | `DELETE /api/v1/coach/authorizations/{coachId}` | 收回后教练立即 403（判定不缓存） |
| 教练看学员 | `GET /api/v1/coach/members` | 仅 COACH；近 7 天容量 + 最近训练日 |
| 学员摘要 | `GET /api/v1/coach/members/{id}/summary` | SUMMARY 返回 `points: null`，DETAIL 才给逐日明细 |
| 通知列表 | `GET /api/v1/notifications?unreadOnly=&limit=` | 只返回自己的通知，未读优先 |
| 未读数 | `GET /api/v1/notifications/unread-count` | 导航红点用 |
| 标记已读 | `POST /api/v1/notifications/{id}/read` | 幂等；他人通知 404 |
| 全部已读 | `POST /api/v1/notifications/read-all` | 返回实际更新条数 |
| 我的授权列表 | `GET /api/v1/coach/authorizations` | 仅 MEMBER；含已收回/已过期，`valid` 服务端算 |
| 教练名录 | `GET /api/v1/coaches` | 只列已通过资质审核（`ACTIVE`）的教练 |
| 发起申请 | `POST /api/v1/coach/requests` | 带训/答疑；未授权 403、待处理≤3 |
| 教练收件箱 | `GET /api/v1/coach/requests/{inbox,mine}` | 教练看收到的、学员看发起的 |
| 接单 / 完成 / 撤回 | `POST /api/v1/coach/requests/{id}/{accept,complete,cancel}` | 条件 UPDATE 流转，冲突 409 |
| 训练笔记 | `GET/PUT /api/v1/sessions/{id}/note` | 1:1 覆盖写；空对象代替 404 |
| 上传照片 | `POST /api/v1/sessions/{id}/photos` | multipart `file`；≤5MB / ≤5 张 |
| 肌群平衡 | `GET /api/v1/stats/muscle-balance` | 六肌群占比 + 偏差提示 |
| 计划完成度 | `GET /api/v1/plans/current/progress` | 完成率 + 时间进度 + 逐周达成率 |
| 替换动作 | `POST /api/v1/plans/{planId}/swap` | 同肌群替换；400 跨肌群 / 409 已练过或重复 |
| 我的徽章 | `GET /api/v1/badges/mine` | 全部徽章 + 是否获得 + 进度；训练结束自动结算，无手动领取 |
| 教练写点评 | `POST /api/v1/coach/comments` | 403 未授权 / 404 对象不属于该学员 / 409 已评过 / 400 内容 10–500 字 |
| 我的点评 | `GET /api/v1/coach/comments/mine` | 学员看收到的点评；教练侧 `GET /coach/comments?memberId=` |
| 我的资质 | `GET /api/v1/coach/qualification` | 仅 COACH；驳回时带回理由与 `canSubmit` |
| 提交资质 | `POST /api/v1/coach/qualification` | 本人提交；已通过或审核中 409；被驳回可重提 |
| 我的模板 | `GET /api/v1/templates/mine` | COACH 看自己 / ADMIN 看全部；`submittable` 由后端算 |
| 提交审核 | `POST /api/v1/templates/{id}/submit` | COACH 本人或 ADMIN；重复提交 409 |
| 待审队列 | `GET /api/v1/audits` | 仅 ADMIN；含模板摘要，避免前端逐个查 |
| 审核决策 | `POST /api/v1/audits/{id}/decision` | `{pass, comment}`；驳回必填理由；重复处理 409 |
| 运营看板 | `GET /api/v1/admin/overview` | 仅 ADMIN；8 个聚合指标，一次查询 |
| 周报 | `GET /api/v1/reports/weekly/{weekStart}` | 归一到周一；已结束周读快照，本周实时 |
| 健康检查 | `GET /actuator/health` | 只暴露 health/info；`/actuator/env`、`/actuator/metrics` 均为 404 |
| 前端 | `http://localhost:5173` | 第 9 周起可用 |
| 接口文档 | `03-源码/docs/api/openapi.yaml` | 用 Apifox / Swagger Editor 打开 |

> 除健康检查、登录、注册外，所有 `/api/**` 都需要 `Authorization: Bearer <token>`
> （拦截器默认全保护 + 白名单放行，见 `WebMvcConfig`）。示例：
>
> ```bash
> # 1) 登录取令牌（jq 可用时）
> TOKEN=$(curl -s -X POST localhost:9080/api/v1/auth/login \
>   -H "Content-Type: application/json" \
>   -d '{"phone":"13800000101","password":"fitmate123"}' | jq -r .data.token)
>
> # 2) 带令牌调用
> curl -X POST localhost:9080/api/v1/sessions -H "Authorization: Bearer $TOKEN"
> curl -X POST localhost:9080/api/v1/sessions/1/sets -H "Authorization: Bearer $TOKEN" \
>      -H "Content-Type: application/json" \
>      -d '{"exerciseId":1,"setIndex":1,"weightKg":100,"reps":8,"rpe":8,"clientToken":"demo-1"}'
> ```
>
> Windows 下没有 `jq` 时，直接从上一步 JSON 里复制 `data.token` 即可。

### 4 已实现状态（2026-12-10，已在 MySQL 8.0.45 上实测）

| 能力 | 状态 | 证据 |
|------|------|------|
| 工程可编译 | ✅ | `mvn package` 成功，产出 30MB 可执行 jar |
| 应用可启动 | ✅ | 连库启动 4.1s，健康检查返回 UP |
| 单元测试 | ✅ | **189 个用例 / 23 个测试类**通过（`mvn test`）；JaCoCo 行覆盖 80.8%（application + domain） |
| 建表脚本 | ✅ | `V1__init.sql`（19 张）+ 增量 `V8/V10/V11` 在 MySQL 8.0.45 上建成 **22 张表**（含生成列索引） |
| 种子数据 | ✅ | `V2__seed.sql`：3 个角色账号 + 12 个动作 + 1 条授权，可重复执行 |
| 动作库接口 | ✅ | 返回 12 条，含肌群/器械中文标签 |
| 打卡链路 | ✅ | 记录 → `t_outbox` → 中继 → `t_daily_stat`，实测见下表 |
| 幂等（写路径） | ✅ | 同 `clientToken` 重放：`duplicated=true`，`t_set_record` 仅 1 行 |
| 幂等（消费路径） | ✅ | 同一 `eventId` 重复投递：`t_daily_stat` 不变，`consume_log` 仍 2 行 |
| 权限与状态校验 | ✅ | 他人会话 403、已结束会话 409 |
| 统计接口 | ✅ | 当日 `total=1400.00`、`totalSets=2`，与库中值一致 |
| 参数校验 | ✅ | 非法次数/缺参/坏 JSON/超范围统一 400 + 业务码 |
| 登录与 JWT | ✅ | 正确密码返回令牌；错误密码/未注册/伪造令牌/无令牌均 401，禁用账号 403 |
| 注册 | ✅ | 手机号以哈希+密文入库、自动创建默认档案、重复注册 409 |
| 令牌隔离 | ✅ | 旧 `X-User-Id` 头已失效（401 缺少访问令牌），身份只认 JWT |
| 前端骨架 | ✅ | Vue 3.5 + Vite 5 + Pinia + Element Plus + ECharts；`npm run build` 通过（vue-tsc 无类型错误） |
| 前后端联调 | ✅ | 经 Vite 代理实测：健康检查 200、登录拿到令牌、动作库 12 条、曲线 7 个点、无令牌 401 |
| 训练计划 | ✅ | 生成 4 周 × 3 练（12 天 / 44 个动作项）；重复生成 409；教练调用 403；放弃后可重建 |
| 计划快照 | ✅ | `t_plan.snapshot_json` 存 3 天结构；模板改版不影响已生成计划 |
| 教练授权（C1） | ✅ | 授予/收回/校验全通；收回后立即 403；SUMMARY 与 DETAIL 返回内容不同 |
| 消息中心 | ✅ | 会话结束 → Outbox → 中继 → 生成通知；未读数 / 已读 / 幂等全通；**8/8 模块完成** |
| 前端 11 页 | ✅ | 新增周报 / 我的教练 / 我的模板 / 管理后台四页；`npm run build` 通过（vue-tsc 无类型错误），产物 1.9 MB |
| 代理联调（新页） | ✅ | 经 5173 代理：当前计划 12 天 44 项、模板 2 套、教练学员 1 人、摘要 4 个点、通知 3 条、越权 403 |
| 审核流（C2） | ✅ | 提交 200 建工单；重复提交 409；驳回缺理由 400；驳回后模板 `REJECTED` 且 `version=2`；重提后通过 → `PUBLISHED`；同工单再审 409 |
| 审核越权 | ✅ | 会员提交 403、教练审核 403、会员看待审队列 403（提示按角色给出） |
| 运营看板 | ✅ | 一次请求返回 8 个指标（会员 2 / 教练 1 / 待审 0 / 已上架 3 / 场次 17 / 组 108 / 容量 40960 / 通知 3） |
| 周报（C4） | ✅ | 本周 `finalWeek=false` 实时算；上周 `finalWeek=true` 且落 `t_weekly_report`；补录后重读仍为旧快照；未来周 400 |
| 会员授权列表 | ✅ | `/coach/authorizations` 返回 3 条（1 生效 + 2 历史），含 `coachName` 与 `valid`；`/coaches` 只列 ACTIVE 教练 |
| 发布包与部署脚本 | ✅ | `build-release.ps1` 产出 31.6 MB（jar 29.6 MB + web + db + deploy）；`/actuator/health` UP，`/actuator/env` 404 |
| 训练提醒（FR-25） | ✅ | 每日 19:00 给"有 ACTIVE 计划且今天没练"的会员发 REMINDER；当天已发则跳过（单测覆盖 4 条规则） |
| 模板下架 | ✅ | `POST /templates/{id}/offline`：管理员下架任意、教练只能下架自己的；重复下架 409、会员调用 403；只改状态不删数据 |
| 审核结果通知 | ✅ | 决策 → `t_outbox(notify.audit.result)` → 中继 → 站内信（驳回带理由）；模板与教练资质共用，按 `targetType` 分派文案 |
| 教练资质审核（FR-17） | ✅ | 教练提交 → 待审队列（与模板混排）→ 通过转 `ACTIVE`（进入教练名录）/ 驳回留理由；重复提交 409、会员调用 403 |
| 成就徽章（FR-27） | ✅ | 6 条规则（首练 / 十次 / 10 吨 / 50 吨 / 连击 7 天 / 覆盖 6 肌群），训练结束自动结算；首次训练即得 3 枚并发 3 条 `BADGE` 通知 |
| 带训 / 答疑申请（FR-20） | ✅ | 四态状态机（申请→接单→完成/撤回），必须先授权、待处理≤3、条件 UPDATE 防并发 |
| 训练笔记与照片（FR-16） | ✅ | 1:1 笔记表 + multipart 上传（JPG/PNG/WebP ≤5MB ≤5 张），落 `uploads/` 由 `/files/**` 提供 |
| 肌群平衡（FR-22） | ✅ | 六肌群组数占比 + 均分基准偏差 + 可执行提示；基准随数据返回 |
| 示范素材（FR-06） | ✅ | `tips` 要领 + `demoUrl` 示范地址 |
| 计划完成度（FR-12/23） | ✅ | 训练结束回写 `t_plan_day.status`，完成率与时间进度分开展示；逐周达成率 |
| 动作替换（FR-11） | ✅ | 同肌群替换、组次与休息不变、快照同步；已练过的训练日 409 |
| 教练点评（FR-19） | ✅ | 点评挂在会话/计划上；需生效授权 + 对象归属校验；同一对象只能评一次（409）；学员收到 `COMMENT` 站内信 |

**教练资质审核实测记录（2026-12-05，后端 9080 + MySQL 8.0.45）**

| 步骤 | 结果 |
|------|------|
| 教练 2 查资质（初始 PENDING、无工单） | `canSubmit=true`，`years=5` |
| 提交资质（NSCA-CPT / 6 年 / 简介） | 200，`status=PENDING`、`canSubmit=false`，生成工单 |
| 重复提交 | 409「资质正在审核中，请等待结果」 |
| 会员调用提交接口 | 403 |
| 管理员待审队列 | 1 条 COACH：「李强 / 教练资质 · 6 年从业 · NSCA-CPT 2023」 |
| 管理员通过 | 工单 `APPROVED`，`t_coach.status=ACTIVE`；6 秒内收到「教练资质审核通过」站内信 |
| 驳回路径 | 理由「证书有效期需覆盖近两年」可从 `GET /coach/qualification` 读到，`canSubmit=true` |
| 驳回后重提 | 200，新工单号（旧工单保留）；再次通过后 `/coaches` 名录恢复 1 人 |

**下架与审核通知实测记录（2026-12-04，后端 9080 + MySQL 8.0.45）**

| 步骤 | 结果 |
|------|------|
| 管理员下架已上架模板 #4 | 200，`status=OFFLINE`，`t_template` 未删行 |
| 再次下架同一模板 | 409「只有已上架的模板可以下架，当前状态：OFFLINE」 |
| 会员调用下架接口 | 403（角色校验在控制器，业务校验在服务层） |
| 教练下架自己创建的模板 #2 | 200，`status=OFFLINE` |
| 教练提交草稿 → 管理员通过 | 工单 `APPROVED`；6 秒内 `t_outbox` 该行 `NEW → SENT` |
| 作者消息中心 | 新增 1 条 `AUDIT`「模板审核通过」，未读数 +1；`consume_log` 出现 `AUDIT:3:v1 / audit-notify` |

**教练授权实测记录（2026-12-01，后端 9080 + MySQL 8.0.45）**

| 步骤 | 结果 |
|------|------|
| 教练看学员列表 | 1 人（张伟），`tonnage7d=6880`，最近训练日 2026-11-28 |
| 教练看摘要（DETAIL） | `points` 3 条，`total=6880.00` |
| 会员收回授权 | 200；库中该行 `status=REVOKED`、`revoked_at` 有值 |
| 收回后教练再查 | 403「未获得该会员的数据查看授权」 |
| 收回后教练列表 | `[]` |
| 重新授权（SUMMARY, 30 天） | 200；新行 ACTIVE，旧行保留为 REVOKED |
| SUMMARY 下查摘要 | `points: null`（只给总量，不给逐日明细） |
| 重复授权 | 409「已存在生效中的授权（至 2026-12-31）」 |
| 会员调教练接口 / 管理员发起授权 | 均 403 |

**计划模块实测记录（2026-12-01，后端 9080 + MySQL 8.0.45）**

| 步骤 | 结果 |
|------|------|
| `POST /api/v1/plans`（会员 1） | 计划 #1，12 个训练日，首日重点「杠铃卧推 · 哑铃肩推」 |
| 再次 `POST` | 409「已有进行中的计划（#1）」 |
| 教练（角色 COACH）调用 | 403「只有会员可以管理自己的训练计划」 |
| `GET /api/v1/plans/current` | `currentWeek=1`，12 天、44 个动作项 |
| `POST /plans/1/abandon` | 200，库中状态 → `ABORTED` |
| 放弃后重新生成 | 计划 #2，ACTIVE；`uk_active_plan` 未冲突 |
| 教练放弃他人计划 | 403（不区分"不存在"与"无权限"） |

**消息中心实测记录（2026-12-02，后端 9080 + MySQL 8.0.45）**

| 步骤 | 结果 |
|------|------|
| 开会话 → 记录 1 组 → 结束 | 200；`t_outbox` 新增 `notify.session.finished`，中继投递为 `SENT` |
| 通知生成 | 1 条 `REPORT`「训练完成」；未读数 `2 → 标记已读 → 1` |
| 同一会话重复结束 | 只生成 1 条通知（`consume_log` 拦截 `SESSION:16:finished:v1`） |
| 教练读通知列表 | `[]`（只返回自己的，不是别人的） |
| 标记他人 / 不存在通知 | 404「通知不存在」 |
| **回归**：开会话后立刻结束 | 修复后 200，`durationSec=0`（修复前 500，见排错清单末行） |

**端到端实测记录（2026-11-27，本机 MySQL 8.0.45）**

| 步骤 | 结果 |
|------|------|
| 记录 100kg × 8 | `duplicated=false`，容量 800 |
| 同 token 重放 | `duplicated=true`，库中仍 1 行 |
| 记录 60kg × 10 | 容量 600 |
| 中继（约 1s 一次） | `t_outbox` 2 条 → `SENT` |
| 日聚合 | `t_daily_stat`：tonnage 1400、sets 2 |
| 查询曲线 | `total=1400.00`、`totalSets=2` |
| 人工重放同一事件 | 聚合不变（幂等表拦截） |

### 5 异步模式（两种，语义一致）

| 模式 | 开启方式 | 适用 | 说明 |
|------|---------|------|------|
| 本地分发（默认） | `MQ_ENABLED=false` | 单机开发/演示 | 进程内路由，无 MQ 依赖；仍走 `t_outbox` 与幂等表 |
| RabbitMQ | `MQ_ENABLED=true` | 答辩加分项（C3 演示） | topic 交换机 `fitmate.event`，队列 `fitmate.stat.daily` |

两种模式**共用同一套 Outbox 与消费幂等**，切换只改配置，业务代码零改动（ADR-007）。

### 6 测试账号（`V2__seed.sql` 提供，密码统一 `fitmate123`）

五个会员体型、目标、训练年限都不同，教练也各有专项 —— 演示时切账号能看到完全不同的数据，
不是同一套数据换个名字。

| 角色 | ID | 手机号 | 姓名 | 说明 |
|------|----|--------|------|------|
| 会员 | 1 | 13800000101 | 王明宇 | 178/76.5，增肌，练 1.5 年，已授权张俊杰（明细） |
| 会员 | 2 | 13800000102 | 张林川 | 172/85，减脂，刚起步 0.5 年，授权刘亮（概要） |
| 会员 | 3 | 13800000103 | 郭宇航 | 183/70，增肌，练 3 年，授权张俊杰（明细） |
| 会员 | 4 | 13800000104 | 沈杰 | 165/58，塑形，练 1 年，授权刘亮（明细） |
| 会员 | 5 | 13800000105 | 路一家 | 176/73，力量，练 2 年，授权王晋杰（明细） |
| 教练 | 10 | 13800000201 | 张俊杰 | NSCA-CPT，6 年，力量举专项；模板「增肌·五分化」「增肌·上下肢分化」 |
| 教练 | 11 | 13800000202 | 刘亮 | ACE-CPT，4 年，减脂塑形；模板「减脂·HIIT 循环」「减脂·空腹有氧」 |
| 教练 | 12 | 13800000203 | 王晋杰 | NASM-CES，3 年，体能康复；模板「塑形·全身循环」「新手入门·全身 2 练」 |
| 管理员 | 20 | 13800000301 | 管理员 | 审核模板/资质、维护动作库、看聚合看板（看不到会员训练明细） |

> 密码统一 `fitmate123`。教练 10 名下还有一个 DRAFT 模板（力量举·Peaking 周期）、教练 11 名下有一个
> DRAFT（减脂 · 两周适应），用来演示「提交审核 → 管理员通过/驳回」整条链路。

> 已实现 `POST /api/v1/auth/login` 与 JWT（HS256，2 小时有效，见 ADR-005）。
> 令牌只含 `userId` 与 `role`，不含手机号等个人信息；越权判定仍在各模块 application 层。

## 前端说明（`frontend/`）

### 页面

| 路由 | 页面 | 内容 |
|------|------|------|
| `/login` | 登录 | 手机号 + 密码，登录后跳回原页面（不在页面上暴露演示账号） |
| `/dashboard` | 训练概览 | 4 个指标卡（总容量/总组数/训练天数/日均）+ ECharts 柱线组合图，可切 7/14/30 天 |
| `/checkin` | 今日打卡 | 开始会话 → 选动作 → 填重量/次数/RPE → 记录（每层显示本场累计）→ 结束会话 |
| `/exercises` | 动作库 | 按肌群、器械筛选，含难度与动作要领 |
| `/plan` | 训练计划 | **先选模板再生成**（可按目标筛选、看教练与动作数），生成后按周切换查看 4 周训练日与动作项；可放弃重来 |
| `/coach` | 我的学员（教练） | 授权学员列表（范围/到期/近 7 天容量）+ 抽屉看摘要；SUMMARY 授权下只给合计 |
| `/notifications` | 消息中心 | 未读优先列表、未读红点、单条/全部已读、只看未读筛选 |
| `/weekly` | 训练周报（会员） | 可选周次（默认上周）；容量/天数/完成率/最佳训练日四卡 + 肌群分布条 + 规则生成的建议；本周标注"还会变" |
| `/my-coaches` | 我的教练（会员） | 授权列表（含已收回/已过期）+ 授权表单（选教练/范围/有效期）+ 收回确认 |
| `/templates` | 我的模板（教练/管理员） | **新建/编辑模板**（按训练日排动作、组次、休息）、提交审核、下架、删除；`submittable` 由后端给，为真才出现「提交审核」 |
| `/admin` | 管理后台（管理员） | 6 个聚合指标 + 待审队列（通过/驳回，驳回强制填理由）+ **动作库管理**（增删改、停用/启用）+ 周报批量重放 |

### 实现要点

- **令牌存 sessionStorage**：关闭标签页即失效；不用 localStorage 以免 XSS 直接取到长期令牌。
- **幂等键由前端生成**：`crypto.randomUUID()` 作为 `clientToken`，同一次点击重试复用同一个键，后端据此判重。
- **会话可恢复**：会话 ID 存 sessionStorage，刷新页面不会丢当前训练。
- **401 统一处理**：axios 响应拦截器清令牌并跳登录，页面不用各写一遍。
- **权限不在前端**：隐藏按钮只是体验，越权拦截在后端 application 层（ADR-005）。
- **按角色分流**：路由 `meta.roles` 声明可访问角色；守卫在刷新后先 `loadMe()` 再判角色，
  不匹配则送回角色首页（教练 → `/coach`，管理员 → `/admin`，会员 → `/dashboard`）。导航项也按角色过滤。
- **404 不等于出错**：`GET /plans/current` 在「还没有计划」时返回 404，
  请求带上 `silent: true`，由页面渲染空态，不弹全局错误提示。
- **未读数不轮询**：只在路由切换时刷新，真实产品应换 SSE/WebSocket。

### 命令

```bash
npm install     # 首次，约 100 个包（源已配 npmmirror）
npm run dev     # 开发，http://localhost:5173，/api 代理到 127.0.0.1:9080
npm run build   # 类型检查 + 生产构建，产物在 dist/（约 1.6MB）
npm run preview # 预览 dist
```

> **Windows 构建报 `esbuild ... Access is denied`**：把临时目录指到项目内即可 ——
> `$env:TEMP="$PWD\.tmp"; $env:TMP="$env:TEMP"; npm run build`。
> 原因是系统临时目录的清理权限被安全软件拦了，与代码无关。

> 前端产物只上传 `dist/`，不在服务器装 Node（§6.6 资源规划：4 GB 内存不叠加 Node 构建）。

## 部署到云服务器

> 目标：一台 4 GB 内存的 Linux（Ubuntu 22.04 已验证流程）单机，Nginx 托管静态文件并把 `/api` 反代到 Spring Boot。
> 全部脚本在 `deploy/` 与 `build-release.ps1`，**不需要在服务器装 Node**（前端本地构建好，只传 `dist/`）。

### 1 服务器初始化（只做一次）

```bash
# 依赖：JDK 21 + MySQL 8 + Nginx
sudo apt update && sudo apt install -y openjdk-21-jdk mysql-server nginx unzip

# 专用账号与目录（不用 root 跑应用）
sudo useradd -r -m -d /opt/fitmate -s /bin/bash fitmate || true
sudo mkdir -p /opt/fitmate/{logs,backup} /etc/fitmate
sudo chown -R fitmate:fitmate /opt/fitmate

# 数据库与账号（密码换成自己的）
sudo mysql -e "CREATE DATABASE IF NOT EXISTS fitmate DEFAULT CHARSET utf8mb4 COLLATE utf8mb4_unicode_ci;"
sudo mysql -e "CREATE USER IF NOT EXISTS 'fitmate'@'localhost' IDENTIFIED BY '__CHANGE_ME__';"
sudo mysql -e "GRANT ALL ON fitmate.* TO 'fitmate'@'localhost'; FLUSH PRIVILEGES;"

# 建表与演示数据（四个脚本按顺序执行，V3/V4 可跳过）
cd /opt/fitmate
for f in V1__init.sql V2__seed.sql V3__demo_history.sql V4__seed_template.sql; do
  mysql -u fitmate -p fitmate < db/$f
done
```

接着放两个系统文件（仓库里都有模板）：

```bash
sudo install -m 600 -o fitmate -g fitmate deploy/env.example /etc/fitmate/env
sudo -u fitmate vi /etc/fitmate/env          # 把 __CHANGE_ME__ 换成 openssl rand 生成的值
sudo install -m 644 deploy/fitmate-backend.service /etc/systemd/system/
sudo install -m 644 deploy/nginx.conf /etc/nginx/conf.d/fitmate.conf
sudo install -m 755 deploy/deploy.sh /opt/fitmate/deploy.sh
sudo systemctl daemon-reload && sudo systemctl enable fitmate-backend nginx
```

> **`JWT_SECRET` 必须换掉**：默认值只用于本地开发，泄漏等于任何人都能伪造令牌（ADR-005）。

### 2 每次发版（在 Windows 上一条命令）

```powershell
$env:FITMATE_HOST="1.2.3.4"; $env:FITMATE_USER="ubuntu"
powershell -ExecutionPolicy Bypass -File .\deploy\push.ps1
```

`push.ps1` 做三件事：本地 `build-release.ps1` 打包 → `scp` 上传到 `/tmp/fitmate-release` → 远端 `sudo deploy.sh`。
`deploy.sh` 会备份旧版本到 `/opt/fitmate/backup/<时间戳>`、替换文件、重启服务、探活 60 秒，**失败自动回滚**。

> Windows 上直接双击/运行 `.ps1` 可能报"禁止运行脚本"：这是执行策略，用
> `powershell -ExecutionPolicy Bypass -File <脚本>` 绕过，不要改全局策略。

### 3 只打发布包（不上传）

```powershell
powershell -ExecutionPolicy Bypass -File .\build-release.ps1          # 跑测试 + 打包
powershell -ExecutionPolicy Bypass -File .\build-release.ps1 -SkipTests
```

产物在 `03-源码/release/`（约 31.6 MB）：`app.jar`、`web/`（前端静态文件）、`db/`（五个 SQL：V1 建表 + V2~V5 种子）、`deploy/`（脚本模板）。

### 4 上线后自检

| 检查 | 命令 / 地址 | 期望 |
|------|------------|------|
| 服务状态 | `systemctl status fitmate-backend` | `active (running)` |
| 进程健康 | `curl http://127.0.0.1:8080/actuator/health` | `{"status":"UP"}` |
| 业务健康 | `curl http://127.0.0.1:8080/api/v1/health` | `code:0`，含 app/version |
| 前端 | `curl -I http://<公网IP>/` | `200`，`text/html` |
| SPA 回退 | `curl -I http://<公网IP>/plan` | `200`（不是 404） |
| 接口联动 | 浏览器登录后看概览曲线 | 有数据 |

### 5 排错

| 现象 | 原因 | 处理 |
|------|------|------|
| `deploy.sh: $'\r': command not found` | 脚本被 Windows 的 CRLF 污染 | 仓库已用 `.gitattributes` 固定 `*.sh eol=lf`；服务器上可 `sed -i 's/\r$//' deploy.sh` |
| 页面 502 | 后端没起来或端口不对 | `journalctl -u fitmate-backend -n 100 --no-pager`；确认 `SERVER_PORT` 与 Nginx `upstream` 一致 |
| `/actuator/health` 返回 DOWN(503) 但业务正常 | RabbitMQ 探针在 MQ 未装时失败 | 已在 `application.yml` 关闭 `management.health.rabbit.enabled`（MQ 是可降级依赖） |
| 上传后仍是旧页面 | 浏览器缓存了 `index.html` | Nginx 对 `/` 已设 `no-cache`；强刷 Ctrl+F5 |
| `mysqld` 占满内存被 OOM | 4 GB 机器默认 buffer pool 偏大 | `innodb_buffer_pool_size=512M`（见 §6.6 资源规划） |
## 排错清单（实测踩过的坑）

| 现象 | 原因 | 处理 |
|------|------|------|
| 后端报 `Port 8080 was already in use`，但 `netstat` 查不到占用 | 8080 落在 Windows **保留端口段**（Hyper-V/WSL 动态保留） | `netsh int ipv4 show excludedportrange protocol=tcp` 确认；改用 `SERVER_PORT=9080` 启动，前端加 `VITE_PROXY_TARGET=http://127.0.0.1:9080`。管理员 `net stop winnat && net start winnat` 可重排保留段 |
| `curl --data-binary '{"phone":"..."}'` 报「请求体格式错误」 | PowerShell 会剥掉单引号内的 JSON 引号 | 把 body 写进 `.json` 文件，用 `--data-binary "@body.json"` |
| 浏览器开 `127.0.0.1:5173` 打不开，`localhost:5173` 正常 | Vite 只监听 IPv6 的 `::1` | 用 `localhost`，或 `vite --host 127.0.0.1` |
| `npm run build` 报 `esbuild ... Access is denied` | 系统临时目录被安全软件拦 | `$env:TEMP="$PWD\.tmp"; $env:TMP="$env:TEMP"` |
| 重启后后端健康检查 200，但打卡报数据库错 | MySQL80 服务未启动 | `net start MySQL80` |
| 开会话后**立刻**结束，`/finish` 报 500，日志 `Out of range value for column 'duration_sec'` | `started_at` 是 `DATETIME`（无小数位），MySQL 四舍五入到下一秒，读回来比 `now()` 还晚；`Duration.toSeconds()` 对负值返回 **-1**，写 `INT UNSIGNED` 越界 | 已在 `WorkoutSession.finish()` 夹紧为 `Math.max(0, seconds)`，并加回归测试 `WorkoutSessionTest.clampsNegativeDuration` |
| `/api/v1/xxx//read`（双斜杠）返回 500 | Spring 6.1 的 `NoResourceFoundException` 被兜底成 500 | 已在 `GlobalExceptionHandler` 单独映射为 404 |

## 构建备注

- **离线构建**：把依赖仓库指向工作区内目录即可，避免写系统 `~/.m2`：
  `mvn -Dmaven.repo.local=./.m2-repo package`
- 依赖首次下载约 50MB，之后增量。
- `target/` 与 `.m2-repo/` 已在 `.gitignore` 中，不入库。

## 提交前检查

- [ ] 无 `node_modules/`、`target/`、`dist/` 等构建产物入库
- [ ] 无明文密钥（`.env` 已在 `.gitignore`）
- [ ] 依赖可一键起（本机 MySQL 服务；`docker-compose.yml` 仅作可选方案，未作为主路径验证）
- [ ] README 步骤实测可用
- [ ] 单测可一键运行且 ≥10 个用例（当前 **189 个 / 23 个测试类** ✅）
- [ ] 端到端冒烟通过：`python scripts/smoke-test.py` → **18/18**（服务需已启动）
- [ ] 表结构与文档一致：`python ../02-开发Skill/arch-doc-sync/scripts/check-ddl-doc-sync.py backend/src/main/resources/db ../01-架构设计文档/架构设计说明书.md` → `[OK]`
- [ ] 接口契约一致：`python ../02-开发Skill/arch-doc-sync/scripts/check-api-contract.py backend/src/main/java/com/fitmate docs/api/openapi.yaml` → `[OK]`（49 = 49）
- [ ] 前端调用都能命中后端路由：`python ../02-开发Skill/arch-doc-sync/scripts/check-frontend-api.py backend/src/main/java/com/fitmate frontend/src/api/endpoints.ts --frontend-client frontend/src/api/client.ts` → `[OK]`
      （**改了 `endpoints.ts` 必跑**：路径少一段前缀时 TypeScript 与后端契约都发现不了，只会在页面上报"接口不存在"）
