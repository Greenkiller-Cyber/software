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
│       │   │   └── outbox/        # 本地消息表 + 中继器
│       │   ├── exercise/          # 动作库（四层完整落地）
│       │   ├── execution/         # 训练执行：会话、组次、打卡写路径
│       │   └── stats/             # 统计：幂等消费 → 日聚合 → 查询
│       │       ├── controller/      # 接入层
│       │       ├── application/     # 应用层
│       │       ├── domain/          # 领域层（无框架注解）
│       │       └── infrastructure/  # 基础设施层（DO / Mapper / Repository 实现）
│       └── resources/
│           ├── application.yml    # 配置，敏感项走环境变量
│           └── db/V1__init.sql    # 建表脚本（与说明书 §4.2 数据字典 1:1）
├── frontend/                      # Vue 3 + Vite（第 9 周起）
├── docs/api/openapi.yaml          # 接口契约
└── docker-compose.yml             # 一键起 MySQL / Redis / RabbitMQ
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
| Node.js + pnpm | 18+ / 8+ | 前端（第 9 周起需要） |

### 2 启动步骤

```bash
# 1. 准备环境变量（禁止把 .env 提交入库）
cp .env.example .env

# 2. 启动依赖服务（MySQL / Redis / MQ）
docker compose up -d

# 3. 建库与建表（首次）
mysql -u root -p -e "CREATE DATABASE fitmate DEFAULT CHARSET utf8mb4;"
mysql -u root -p fitmate < backend/src/main/resources/db/V1__init.sql

# 3.5 演示数据（可选，但答辩必做：否则统计页全是空图）
mysql -u root -p fitmate < backend/src/main/resources/db/V2__seed.sql

# 若中文被控制台代码页弄乱（报 Data too long / 乱码），改用 source + 显式字符集：
#   mysql -u root -p fitmate --default-character-set=utf8mb4 -e "source <绝对路径>/V2__seed.sql"

# 4. 启动后端
cd backend
mvn spring-boot:run
# 或：mvn package && java -jar target/fitmate-backend-0.1.0-SNAPSHOT.jar

# 5. 启动前端（第 9 周起）
cd ../frontend
pnpm install && pnpm dev
```

> 环境变量（`application.yml` 中已给出默认值，可用同名环境变量覆盖）：
> `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` / `SERVER_PORT`

### 3 验证

| 项 | 地址 | 预期 |
|----|------|------|
| 后端健康检查 | `http://localhost:8080/api/v1/health` | `{"code":0,"data":{"status":"UP",...}}` |
| 登录 | `POST /api/v1/auth/login` | 返回 `token`（见下方测试账号） |
| 当前用户 | `GET /api/v1/auth/me` | 需 `Authorization: Bearer <token>` |
| 动作列表 | `http://localhost:8080/api/v1/exercises` | 需令牌，返回动作数组 |
| 开始训练 | `POST /api/v1/sessions` | 需令牌；返回会话 ID 与 ONGOING |
| 记录一组 | `POST /api/v1/sessions/{id}/sets` | 需 `clientToken`；重复提交返回 `duplicated=true` |
| 容量曲线 | `GET /api/v1/stats/tonnage?from=&to=` | 返回每日容量与总组数 |
| 前端 | `http://localhost:5173` | 第 9 周起可用 |
| 接口文档 | `03-源码/docs/api/openapi.yaml` | 用 Apifox / Swagger Editor 打开 |

> 除健康检查、登录、注册外，所有 `/api/**` 都需要 `Authorization: Bearer <token>`
> （拦截器默认全保护 + 白名单放行，见 `WebMvcConfig`）。示例：
>
> ```bash
> # 1) 登录取令牌（jq 可用时）
> TOKEN=$(curl -s -X POST localhost:8080/api/v1/auth/login \
>   -H "Content-Type: application/json" \
>   -d '{"phone":"13800000001","password":"fitmate123"}' | jq -r .data.token)
>
> # 2) 带令牌调用
> curl -X POST localhost:8080/api/v1/sessions -H "Authorization: Bearer $TOKEN"
> curl -X POST localhost:8080/api/v1/sessions/1/sets -H "Authorization: Bearer $TOKEN" \
>      -H "Content-Type: application/json" \
>      -d '{"exerciseId":1,"setIndex":1,"weightKg":100,"reps":8,"rpe":8,"clientToken":"demo-1"}'
> ```
>
> Windows 下没有 `jq` 时，直接从上一步 JSON 里复制 `data.token` 即可。

### 4 已实现状态（2026-11-27，已在 MySQL 8.0.45 上实测）

| 能力 | 状态 | 证据 |
|------|------|------|
| 工程可编译 | ✅ | `mvn package` 成功，产出 30MB 可执行 jar |
| 应用可启动 | ✅ | 连库启动 4.1s，健康检查返回 UP |
| 单元测试 | ✅ | 27 个用例通过（`mvn test`） |
| 建表脚本 | ✅ | `V1__init.sql` 在 MySQL 8.0.45 上建成 **19 张表**（含生成列索引） |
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
| 其余模块（plan/coach/notify） | ⬜ 未开始 | 按 `execution` 模板复制 |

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

### 5 测试账号（`V2__seed.sql` 提供，密码统一 `fitmate123`）

| 角色 | ID | 手机号 | 密码 | 说明 |
|------|----|--------|------|------|
| 会员 | 1 | 13800000001 | fitmate123 | 张伟，目标增肌，已授权教练 2 看明细 |
| 教练 | 2 | 13800000002 | fitmate123 | 李强，资质已通过（ACTIVE） |
| 管理员 | 3 | 13800000003 | fitmate123 | 审核与运营 |

> 已实现 `POST /api/v1/auth/login` 与 JWT（HS256，2 小时有效，见 ADR-005）。
> 令牌只含 `userId` 与 `role`，不含手机号等个人信息；越权判定仍在各模块 application 层。

## 构建备注

- **离线构建**：把依赖仓库指向工作区内目录即可，避免写系统 `~/.m2`：
  `mvn -Dmaven.repo.local=./.m2-repo package`
- 依赖首次下载约 50MB，之后增量。
- `target/` 与 `.m2-repo/` 已在 `.gitignore` 中，不入库。

## 提交前检查

- [ ] 无 `node_modules/`、`target/`、`dist/` 等构建产物入库
- [ ] 无明文密钥（`.env` 已在 `.gitignore`）
- [ ] `docker compose up` 可一键起依赖
- [ ] README 步骤实测可用
- [ ] 单测可一键运行且 ≥10 个用例（当前 14 个 ✅）