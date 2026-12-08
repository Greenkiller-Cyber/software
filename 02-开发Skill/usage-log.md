# Skill 使用记录（usage-log）

> 任务书 5.2：**≥5 次真实使用**，每次包含"日期 / 场景 / AI 生成了什么 / 我修改了什么 / 为什么"，并体现「发现问题 → 改进 Skill」的迭代闭环。
> 罗列流水账不算分（该项 0 分）；本条要求占 8 分中的 2 分。

## 记录总表

| 序号 | 日期 | 场景 | 使用的 Skill | AI 产出是否有问题 | 是否回头改了 Skill |
|------|------|------|------------|-----------------|------------------|
| 1 | 2026-11-23 | 搭建后端工程骨架与四层目录 | project-scaffold | 是（PowerShell 脚本被策略拦截） | 是（改写为 Python） |
| 2 | 2026-11-23 | 新增首个业务模块 exercise | module-generator | 是（DO 与领域对象混在一起） | 是（补强制约束） |
| 3 | 2026-11-23 | 用分层校验脚本检查真实代码 | module-generator | 是（脚本把框架 import 误判为同层依赖） | 是（修正判定逻辑） |
| 4 | 2026-11-27 | 打卡链路（Outbox + 幂等消费） | module-generator + project-scaffold | 是（Mapper 扫描不到 / 脚本 GBK 崩溃） | 是（包结构 + 脚本编码） |
| 5 | 2026-11-27 | 接本地 MySQL 做真实验证 | project-scaffold + module-generator | 是（中文 SQL 管道转码 / 异步断言早于收敛） | 是（seed 脚本 + 中继延迟） |
| 6 | 2026-11-27 | 账号模块与 JWT 登录 | module-generator | 是（`@Transactional(readOnly=true)` 里写库） | 是（模板加约束说明） |
| 7 | 2026-11-28 | 前端脚手架（4 个页面） | project-scaffold | 是（peer 冲突 / esbuild 临时目录 / 只监听 IPv6） | 是（补环境自检三条） |
| 8 | 2026-12-01 | 训练计划模块 | module-generator | 是（Windows 保留端口段 / PowerShell 引号吃 JSON） | 是（README 排错清单） |
| 9 | 2026-12-02 | 通知模块（会话结束 → 训练通知） | module-generator | 是（finish 接口从未被调用，DATETIME 取整导致负时长 500） | 是（领域层夹紧 + 回归测试 + 404 映射） |
| 10 | 2026-12-03 | 发布脚本与生产配置（prod profile / Nginx / systemd） | project-scaffold | 是（PS 5.1 无 BOM 解析中文崩 / 执行策略拦脚本 / MQ 探针拖垮健康检查） | 是（.ps1 带 BOM、Bypass 调用、关闭 rabbit 探针） |
| 11 | 2026-12-03 | 补审 / 周报 / 提醒三个模块并核对文档 | module-generator + arch-doc-sync | 是（JaCoCo 在中文路径静默失败 / `@Mapper` 不能是内部接口 / 文档状态机比代码多两个状态） | 是（验收清单加覆盖率与状态机对照，usage-log 记坑） |
| 12 | 2026-12-04 | 补模板下架与审核结果通知 | module-generator + arch-doc-sync | 是（`sc` 别名生成垃圾文件被提交 / jacoco:report 单跑拿旧 exec 算出 61.7% / 契约脚本漏参） | 是（验收清单加"提交前看 --stat"与"改完 Controller 就跑契约比对"） |
| 13 | 2026-12-05 | 教练资质审核（FR-17），复用同一套工单 | module-generator + arch-doc-sync | 是（事件字段改名漏改断言 / here-string 反引号被转义 / 文档里的文件数比实测少 63） | 是（验收清单加"跨模块状态变更走端口"与"数量必须来自脚本输出"） |
| 14 | 2026-12-08 | 成就徽章（FR-27），第四个消费者 + 复合唯一键缺陷 | module-generator + arch-doc-sync | 是（消费幂等表唯一键只有 event_id，第二个消费者永远插不进去 / 周报测试写死日期到今天就红 / java.time 不注册模块导致事件静默丢失） | 是（验收清单加"多消费者必须验唯一键"与"测试不得写死今天"） |
| 15 | 2026-12-08 | 教练点评（FR-19），多态对象 + 数据级授权
| 16 | 2026-12-08 | 计划完成度 / 动作替换（FR-12/23/11），揪出「状态从来没人写」
| 17 | 2026-12-08 | 训练笔记与照片（FR-16）
| 18 | 2026-12-08 | 带训/答疑申请（FR-20），四态状态机 + 通用一对一通知事件 | module-generator | 是（app 层直接注入 infrastructure 实现被分层脚本拦下 / -else 被新卡片从句法上打断，构建才报错 / 事件载荷缺 eventId 时幂等退化） | 是（新增检查项：应用层只依赖端口；模板插块后必须重新检查 v-if/v-else 配对） |、肌群平衡（FR-22）、示范素材字段（FR-06） | module-generator | 是（`Path.toUri()` 目录不存在时无尾斜杠，上传成功但 `/files/**` 全 404 / multipart 缺字段与超限默认落到 500 / `spring:` 块重复会被 SnakeYAML 拒绝） | 是（新增检查项：静态资源映射必须校验尾斜杠；可预期的客户端错误不得落到兜底 500） | | module-generator | 是（`t_plan_day.status` 全仓没有一处写成 DONE，完成率长期为 0 / 训练日 ID 没暴露，前端根本没法从计划开练 / 400 文案与实现不一致） | 是（新增检查项：新增状态字段必须同时回答「谁把它写成非初始值」；对外 VO 必须能支撑主路径的参数传递） | | module-generator + arch-doc-sync | 是（IF-08 被并进 IF-09 成 10 单元格坏行，编辑器看不出来 / 负向用例用错了会话 ID 导致假通过） | 是（新增 check-md-tables.py 校验表格列数与围栏平衡；负向用例必须构造真正不属于该学员的对象） |

---

## 2026-11-23　后端工程骨架初始化

- **场景**：需要从零生成一个 Spring Boot 四层工程骨架（12 个目录、`.env.example`、包名 `com.fitmate`）。
- **使用的 Skill**：project-scaffold
- **AI 初次产出**：生成了 `init-project.ps1`，用 PowerShell 建目录并写模板文件。
- **我的修正**：
  1. 本机执行策略禁止运行 `.ps1`（`PSSecurityException`），改为 Python 脚本 `init-project.py`；
  2. 同步更新 SKILL.md、`02-开发Skill/README.md` 与根 README 中的调用示例；
  3. 补 `--dry-run` 与 `--verify` 两个开关，先看将创建什么再落盘。
- **为什么**：Skill 的产出必须能在**目标机器**上直接跑通。环境相关的能力（脚本语言）不能想当然，
  否则"自动化"反而变成一次额外排障。
- **页数账**

加了状态机、IF-08、3 条验证记录、1 行追溯，字面上要涨约 1.5 页；为了守住 70 页上限（当前 69 页），
同时做了三处压缩：类图只画实体与关系（字段指向 §4.2）、`common/` 目录树压成 3 行、
11-23/11-27 的 9 条早期记录并成 2 条。**压缩不是删证据，是删重复** —— 类图的字段本来就和数据字典重复维护。

**对 Skill 的改进**：「前置检查」增加一条——Windows 下不依赖 `.ps1`，统一用 Python；
  并在「常见错误」记录执行策略拦截这一坑。

---

## 2026-11-23　新增 exercise 模块（动作库）

- **场景**：新增第一个业务模块：Controller + ApplicationService + Repository + DO + Mapper + 单测。
- **使用的 Skill**：module-generator
- **AI 初次产出**：生成了一个 `Exercise` 类，直接用 MyBatis-Plus 的 `@TableName` / `@TableId` 注解，
  并在 Service 里注入 Mapper 直接查询。
- **我的修正**：
  1. 拆成两层：`domain.Exercise`（纯 record，无任何框架注解）+ `infrastructure.persistence.ExerciseDO`（带 MP 注解）；
  2. Repository 接口放 `domain`（端口），实现放 `infrastructure`（适配器），Service 只依赖接口；
  3. Service 里加 `@Transactional(readOnly = true)`，明确只读事务边界。
- **为什么**：若领域对象带 `@TableName`，`domain` 层就依赖了 ORM 框架，R-02 直接破功；
  后续换持久化方案（如换 JDBC）时领域代码全要改。**依赖倒置的收益在换实现时才体现**，
  但违反它的成本在第一天就埋下了。
- **对 Skill 的改进**：在「强制约束」补第 5 条"领域对象禁止出现任何持久化注解"，
  并把 DO/领域对象分离写进模板（生成时直接产出两个类）。

---

## 2026-11-23　用 check-layering.py 校验真实代码（发现脚本自身缺陷）

- **场景**：骨架代码写完后，用 Skill 自带的分层校验脚本检查是否符合 R-01~R-04。
- **使用的 Skill**：module-generator（附带 `scripts/check-layering.py`）
- **AI 初次产出**：脚本报出 3 处"违规"，全部是误报：
  - `import org.springframework.stereotype.Service` → 被判为"application 依赖 application"
  - `import org.apache.ibatis.annotations.Mapper` → 被判为"infrastructure 依赖 infrastructure"
  - `import org.springframework.stereotype.Repository` → 同上
- **我的修正**：
  1. 定位根因：`target_layer()` 取 import 的**末段**匹配层名，而 `Service` / `Mapper` / `Repository`
     恰好是框架类的名字，被当成了本项目分层；
  2. 改为**只有 `base-package` 前缀内的 import 才参与层间判定**，第三方包单独走 `FORBIDDEN_IMPORT` 黑名单；
  3. 同时把"同层内部引用"加入白名单（一个层当然可以引用自己的类）；
  4. 反向验证：故意在 `domain` 放一个 `@Component` 类，脚本能准确报出 R-02 违规，说明修复没有把检查能力削弱。
- **为什么**：**校验工具自身的假阳性比不检查更有害**——它会训练人"看到红字就忽略"，
  最终真正的违规也被无视。这条修正的价值不在代码，而在保住校验的可信度。
- **对 Skill 的改进**：在 SKILL.md 的「自检」章节注明"脚本对第三方 import 不判定层间依赖"，
  并把这条写进 `arch-doc-sync` 的联动说明（文档-代码一致性检查同样只认项目内引用）。

---

## 2026-11-27　打卡链路（Outbox + 幂等消费）：被扫描范围与校验脚本各坑了一次

- **场景**：实现 C3 异步场景——组次写入 → 本地消息表 → 事件投递 → 日聚合，含幂等消费与重试。
- **使用的 Skill**：module-generator（生成 execution / stats 两个模块骨架）
- **AI 初次产出（两个真实缺陷）**：
  1. 把 `OutboxMapper` 放在 `com.fitmate.common.outbox`，而启动类只扫描 `com.fitmate.**.infrastructure.persistence`，
     应用启动直接失败：`required a bean of type 'OutboxMapper' that could not be found`；
  2. `check-layering.py` 在 Windows 控制台（GBK）打印 `✅` 时抛 `UnicodeEncodeError`，
     **校验其实通过了，退出码却是 1** —— CI 会把它当成失败。
- **我的修正**：
  1. 把 `OutboxDO` / `OutboxMapper` / `OutboxRepositoryImpl` 移到 `common/outbox/infrastructure/persistence/`，
     与「实现放 infrastructure」的约定一致，也让扫描规则保持单一；没有用"把扫描范围放大"来绕过，
     因为那会把 `OutboxRepository` 这类接口也当成 Mapper 注册；
  2. 脚本开头 `sys.stdout.reconfigure(encoding="utf-8", errors="replace")`，并把 `✅/❌` 换成 `[OK]/[FAIL]`；
     重跑后退出码为 0。
- **为什么**：两个缺陷都是"通过/失败信号本身出错"的类型——前者让应用起不来（很容易发现），
  后者更危险：**它让人在真正违规时也看到红色输出，久而久之就不再信任校验**。
  工具的正确性要和被测代码一样被验证，这次就是靠"故意传错参数跑一遍"暴露出来的。
- **对 Skill 的改进**：`project-scaffold` 的目录规范里补一条"Mapper 必须落在 `infrastructure/persistence` 下"；
  `module-generator` 的模板把 Outbox/事件相关类按同一规则生成。

---

## 2026-11-27　接入本地 MySQL 做真实验证：两次"验证方法"的错

- **场景**：本机有 MySQL 8.0.45，把 `V1__init.sql` 真正跑起来，验证唯一约束幂等、`ON DUPLICATE KEY` 累加与 Outbox 投递。
- **使用的 Skill**：project-scaffold（建库建表步骤）+ module-generator（验证脚本组织）
- **踩到的两个坑（都不是业务代码的错）**：
  1. **把中文 SQL 通过管道喂给 mysql 客户端**，字符串被按控制台代码页转码，报
     `ERROR 1406 Data too long for column 'nickname'`；改用 `source` 时又因路径含中文报"打不开文件"。
     最终把脚本复制到 ASCII 临时路径 + `source` + `--default-character-set=utf8mb4` 才稳定。
  2. **在异步链路"写完就读"**：记录组次后立刻断言 `t_daily_stat`，而 Outbox 中继此时还没跑（首次延迟 5s），
     于是得出"中继没投递"的错误结论——实际上是我的验证脚本把进程提前杀了。
- **我的修正**：
  1. 验证脚本统一用"文件 + `source` + 显式字符集"，不再用管道传含中文的 SQL；
  2. 异步断言前等待**收敛**（轮询 `t_outbox.status='SENT'` 直到超时），而不是 `sleep` 一个拍脑袋的秒数；
  3. 把中继的首次延迟从 5s 降到 2s、轮询 1s —— 演示时统计能在 1–2 秒内刷新，也减少验证等待。
- **为什么**：这两次都不是"代码有 bug"，而是**验证本身不可靠**。异步系统的正确性断言只有两种写法：
  要么等状态收敛，要么直接读事实表对账；`sleep` 出来的"通过"和"失败"都不可信。
  如果不是多看了一眼日志里的 `SELECT ... FROM t_outbox` 时间戳，我就会去改一段本来正确的投递代码。
- **对 Skill 的改进**：`project-scaffold` 的 README 模板里加上 `V2__seed.sql` 与"演示账号"占位，
  并注明"含中文的 SQL 请用 `source` 执行，避免管道转码"。

---

## 2026-11-27　只读事务里写库：一个被 500 掩盖的语义错误

- **场景**：账号模块落地 `AuthService.login`，成功后更新 `last_login_at`。
- **现象**：登录接口返回 `{"code":50001,"message":"服务器内部错误"}`，日志里只有一行"未预期异常"，
  真正的异常是 `java.sql.SQLException: Connection is read-only`。
- **根因**：方法上标了 `@Transactional(readOnly = true)`（习惯性照抄查询方法），
  而 Spring 在只读事务中会把连接设为 read-only，MySQL 直接拒绝 `UPDATE`。
  注册接口能成功、登录却失败，因为注册本来就是写事务，掩盖了这个问题。
- **我的修正**：登录改回读写事务，并在方法注释里写明"**不能标 readOnly，因为会写 last_login_at**"。
- **为什么值得记**：`readOnly` 是性能优化，不是"安全声明"。把它当语法糖随手加，
  一旦方法体后来越来越多地"顺手写一条"，就会在运行期炸开，而且被全局异常处理器吞成 500 ——
  排查成本远高于当初省下的那点优化。判断标准是**方法是否产生持久化副作用**，不是"看起来像查询"。
- **对 Skill 的改进**：`module-generator` 的 service 模板里，查询方法默认 `readOnly = true`，
  但模板注释加了一句"若方法内出现任何写操作，必须去掉该属性"，并把 `last_login_at` 这类
  "读操作附带的副作用"列为典型反例。

---
## 2026-11-28　前端脚手架：三次"环境问题伪装成代码问题"

- **场景**：按 ADR-002 落地 Vue 前端（登录/概览/打卡/动作库 4 个页面）。
- **三个坑，全部与业务代码无关，但都会让人误判**：
  1. **npm 依赖树冲突**：`pinia@2.3` 要求 `vue ^3.5`，而文档写的是 Vue 3.4。第一次想用 `--legacy-peer-deps` 绕过，
     被自己否掉 —— 那等于把冲突藏起来，换台机器重装可能又炸。最终**升 Vue 到 3.5 并回改文档**，
     顺带发现 `vue-router@4.6` 也需要 3.5，说明生态已经整体前移。
  2. **esbuild 报 `Access is denied`（不是编译错误）**：`vite build` 在删除系统临时目录下的文件时被拒，
     报错栈看起来像构建失败。真相是安全软件拦了 `%TEMP%`，把 `TEMP` 指到项目内 `.tmp/` 立刻通过。
  3. **Vite 只监听 `::1`**：`curl 127.0.0.1:5173` 返回 `000`，但 `localhost:5173` 正常。
     如果只用 IPv4 去探测，会得出"前端没起来"的错误结论。
- **我的修正**：
  1. 版本冲突一律**改依赖或改文档**，不用 `--legacy-peer-deps`；
  2. 构建类报错先看**是不是环境/权限**，再怀疑代码 —— 用 `$env:TEMP="$PWD\.tmp"` 复现验证；
  3. 探测本地服务同时试 `localhost` 与 `127.0.0.1`，两者在 Windows 上可能解析到不同协议栈。
- **为什么值得记**：这三个问题都会被报错信息"误导"到错误的修复方向。尤其第 2 个：
  报错栈里全是 esbuild 内部函数，很容易去翻 rollup 配置，实际只需要改一个环境变量。
- **对 Skill 的改进**：`project-scaffold` 的前端模板补三段"环境自检"：
  依赖 peer 冲突时先看要求而非绕过；构建前把 `TEMP` 指到项目内；联调探测脚本同时覆盖 IPv4/IPv6。

---
## 2026-12-01　"端口被占用"但 netstat 查不到：Windows 保留端口段

- **场景**：实现训练计划模块后启动后端联调，报 `Port 8080 was already in use`。
- **误导性**：`netstat -ano | findstr :8080` 什么都没有，`Get-NetTCPConnection` 也查不到监听。
  按常规思路会去杀进程、换端口、怀疑残留的 jar —— 全都不解决。
- **真正原因**：`netsh int ipv4 show excludedportrange protocol=tcp` 显示 **8047–8146 整段被 Windows 保留**
  （Hyper-V / WSL 的动态端口保留，重启后重新随机，跟我的进程无关）。
  落在保留段里的端口绑定会直接失败，但不会出现在 netstat 里 —— 所以"查不到占用"和"启动失败"同时成立。
- **我的修正**：
  1. 用排除段命令确认，而不是继续在进程层面找；
  2. 保留段是系统级的，改端口比对抗系统更划算：本次联调用 `--server.port=9080`，
     并把前端代理改成读 `VITE_PROXY_TARGET`（默认仍是 8080，不破坏文档与其他机器）；
  3. 把这条写进 README 排错清单 —— 它在任何 Windows 开发机上都会复现。
- **顺带记一个**：PowerShell 里 `curl --data-binary '{"phone":"..."}'` 的单引号内 JSON 会被参数解析剥掉引号，
  后端收到 `{phone:...}` 报"请求体格式错误"。改成写临时 `.json` 文件 + `--data-binary "@file"` 才稳定。
- **为什么值得记**：两次"看起来是代码/配置问题"的故障，根因都在 Windows 与 PowerShell 的引号、端口规则上。
  先验证环境假设，再改代码。

---
## 2026-12-02　"结束训练"偶发 500：DATETIME 取整把时长算成了负数

- **场景**：实现 notify 模块（会话结束 → 生成训练通知），联调时先开一个会话、立刻点结束，
  接口返回 `{"code":50001,"message":"服务器内部错误"}`。同一个接口隔几秒再调就正常。
- **误导性**：报错是 500，日志里是 `DataIntegrityViolationException: Out of range value for column 'duration_sec'`。
  第一反应是"字段类型不对/值太大"，会去查 DDL 是不是该用 BIGINT，或者怀疑前端传了离谱的时间。
- **真正原因**：`t_workout_session.started_at` 是 **`DATETIME`（0 位小数）**，MySQL 写入时**四舍五入**到整秒：
  `15:15:27.677` 被存成 `15:15:28`。于是"刚开会话就结束"时，读回来的 `startedAt` 比 `now()` 还晚 0.3 秒，
  `Duration.between(startedAt, now())` = **-380ms**，而 `Duration.toSeconds()` 对这种负值返回 **-1**（不是 0，
  它把小数部分放进 nano 后整体向下取整）。`-1` 写进 `INT UNSIGNED` 直接越界。
- **为什么之前一直没发现**：历史联调只测过"记录组次"，**从来没调用过 `/sessions/{id}/finish`** ——
  接口存在、单测覆盖了会话状态机，但没人在真实数据库上跑过"立刻结束"这个时序。
  是加通知模块（必须在 finish 之后取时长）才把它逼出来的。
- **我的修正**：
  1. 领域层夹紧：`int seconds = (int) Math.max(0, Duration.between(startedAt, end).toSeconds())`，
     并在 `finish()` 上写明原因（时长不可能为负，属于领域不变量，不是"数据脏了"）；
  2. 补回归测试 `WorkoutSessionTest.clampsNegativeDuration`：构造 `startedAt = now().plusSeconds(2)` 的会话，
     断言落库时长是 0 而不是 -1；
  3. 没有改 DDL 成 `DATETIME(3)` —— 那会牵动全库 19 张表的时间列口径，
     而"夹紧到 0"本来就是对业务正确的表达（差 0.3 秒不该记成 1 秒）。
- **顺带记一个**：`/api/v1/notifications//read`（前端拼出双斜杠）返回 500 而不是 404。
  原因是 Spring 6.1 起静态资源缺失抛 `NoResourceFoundException`，被兜底 `Exception` 处理器接住。
  已在 `GlobalExceptionHandler` 单独映射为 404 —— 调用方拼错地址不该由服务端背 500。
- **为什么值得记**：这是"新功能暴露旧缺陷"的典型。**没被调用的接口等于没写**，
  联调必须覆盖每个已发布端点的最短路径（open → set → finish），而不是只测"能存数据"。
- **对 Skill 的改进**：`module-generator` 的验收清单加一条：
  「新增消费者/依赖某状态时，先跑一遍该状态的**生产端点**的最小闭环，再写消费者」。

---

## 2026-12-03　补三块功能，并让文档追上代码

**场景**：按"8 个一级模块"的目标补齐 `admin`（审核）、`stats` 的周报、`notify` 的每日提醒；
随之要把说明书、README、openapi 里"7 个模块 / 6 个页面 / 64 个用例"这些旧数字全部改一遍。

**AI 生成了什么**

- `admin` 的 12 个类（领域、应用、控制器、DO/Mapper）、周报的 9 个类、提醒的 4 个类；
- 三个模块的 26 个单测；
- `UsageLog` 之外，还顺手改了一版 `pom.xml`（加 JaCoCo）与 `openapi.yaml`。

**我改了什么（三处 AI 产出有问题）**

1. **`@Mapper` 写成了内部接口**：AI 把 `TemplateReviewMapper` 放进 `TemplateGatewayImpl` 内部，
   编译通过、启动也通过，但运行时 MyBatis 不扫描内部接口，注入为 null → 调审核接口时 NPE。
   改为顶层接口后正常。**这类错误编译器帮不了，只能跑一次真实请求。**
2. **JaCoCo 报告一直空**：AI 先怀疑 surefire 的 `argLine` 覆盖了 agent 参数，改了三处配置都没用。
   实测发现 agent 写不进含中文的路径，且失败时**不报错**（`missing execution data file`）。
   用 `mklink /J C:\fm-backend <仓库路径>` 映射到 ASCII 路径后立刻出报告：行覆盖 76.9%。
3. **文档比代码多两个状态**：AI 起草的审核状态机有「已通过 → 已上架 → 已下架 → 申诉重审」，
   代码里其实只有 DRAFT / PENDING / PUBLISHED / REJECTED，且通过即上架（同一事务）。
   要么补代码、要么改文档 —— 考虑到"下架"没有产品需求，改文档并把它写进 §8.3「本期未完成项」。

**为什么这样处理**

- 第 1 条：**能编译不等于能运行**。MyBatis 的接口扫描、Spring 的条件装配、Jackson 的反序列化
  都属于"运行时才知道"的约束，验收必须以真实请求为准（这次是 `POST /templates/3/submit`）。
- 第 2 条：**工具的静默失败最贵**。花了近一小时在配置上，真正的定位手段是"把参数抄到最小环境跑一次"，
  证明工具本身在 ASCII 路径下能工作，才敢断定是路径问题。
- 第 3 条：宁可承认"下架没做"，也不要为了迁就图去补一个没人用的接口 ——
  **文档的作用是描述系统，不是描述愿望**。

**对 Skill 的改进**

- `module-generator` 的验收清单新增两条：「`@Mapper`/`@Component` 必须是顶层类型」「覆盖率报告必须能打开且 `jacoco.exec` > 0 字节」；
- `arch-doc-sync` 新增对照项：「状态机图的状态集合 == 数据库枚举集合」，不一致时输出警告；
- README 增加「JaCoCo 中文路径」排错条目，避免下次再花一小时。

**顺带说明**：本轮把 8 个模块、30 个子功能、19 张表、90 个用例、177 个分层文件这些数字统一了一遍，
并写了 `md2docx.py`（放进 `arch-doc-sync/scripts/`，用来实测页数）与 `check-api-contract.py`（比对 Controller 注解与 openapi 的端点集合，一次就查出 3 处契约与代码不符）把说明书排成 DOCX 再导 PDF 数页：小四 12pt / 1.5 倍行距为 **68 页**，确认落在"40–70 页"区间内。

## 2026-12-04 · 补两个缺口：模板下架 + 审核结果通知（并推翻上一轮的一个判断）

**背景**

上一轮我把「下架」从状态机图里删掉，理由是"没有产品需求"，并写进了 §8.3「本期未完成项」。
今天回头看，这个判断是错的 —— 不是因为评分要求，而是因为**审核流没有"撤回"就不闭环**：
模板上架后发现内容有问题，只能看着它继续被会员选走。快照隔离（§4.3）已经把下架的成本压到
"一行 UPDATE"，不做反而显得是没想到。

顺带把 `notify.audit.result` 补上了：这张表在 §6.5 里挂了一周的"⚠️ 未实现"，
作者提交完只能反复刷新「我的模板」猜结果 —— 功能能跑，但体验是断的。

**AI 生成了什么**

- `admin/domain/TemplateAuditedEvent`（事件即事实，`AUDIT:{taskId}:v1` 作幂等键）；
- `notify/application/AuditNotifier`（消费者，复用 `t_event_consume_log` 去重）；
- `AuditService` 增加 `publishAudited()` 与 `offlineTemplate()`，`TemplateGateway` 端口加 `offline()`；
- `TemplateReviewMapper.offline()`：`UPDATE ... WHERE status='PUBLISHED'`，影响行数 0 → 409；
- 前端「我的模板」加下架按钮 + 二次确认文案（说明"历史计划读快照，不受影响"）；
- 12 个单测（下架 5、事件 3、通知 4），总用例 90 → 102。

**我改了什么（三处 AI 产出有问题）**

1. **`sc query MySQL80` 生成了一个叫 `query` 的文件**。PowerShell 里 `sc` 是 `Set-Content` 的别名，
   命令把 "MySQL80" 写进了当前目录的 `query` 文件，而我下一条命令 `git add -A` 就把它提交了。
   `git show --stat` 里一行 `query | 1 +` 很扎眼，用 `git rm --cached` + `--amend` 修掉。
   **教训：`git add -A` 之前先看 `git status --short`，提交之后看 `--stat` 的文件清单，而不是只看行数。**
2. **覆盖率从 76.9% 掉到 61.7%**。原因是单独跑 `jacoco:report`：它拿**上次**的 `jacoco.exec`
   配**这次**新编译的 class，新增类（AuditNotifier 等）算成"未覆盖"，分母还变大了。
   改成 `mvn test jacoco:report` 一次跑完，得到 78.5%（application + domain，839 行）。
   **教训：覆盖率是"一次构建的产物"，不能把 exec 和 class 分开更新。**
3. **`check-api-contract.py` 少传一个参数**，脚本报用法错误而不是"检查通过"。
   这个设计是对的（宁可失败也不静默跳过），但我的调用习惯错了 —— 加完新接口应当立刻跑一次，
   而不是等提交前。现在它是我改完 Controller 后的固定动作。

**为什么这样处理**

- 下架用**条件更新**而不是"先查再改"：两个管理员同时点下架，第二个会拿到 409 而不是把
  `OFFLINE` 改成 `OFFLINE` 还以为成功了。这与审核决策用的是同一套手法（§6.3 图 6-1）。
- 审核通知走**事件**而不是在 `AuditService` 里直接写通知：通知多一次插入，失败会把整个决策回滚 ——
  "管理员点了通过却报错"是最难解释的失败。事件与决策同事务落 `t_outbox`，
  语义上等价于"决定成功就一定有通知"，只是晚几秒（实测 6 秒内到）。
- 通知文案里**原样带审核意见**：驳回时作者最需要看的就是理由，让他去另一个页面找没有意义。

**对 Skill 的改进**

- `arch-doc-sync` 的验收清单加一条：「改了 Controller 就跑 `check-api-contract.py`，不要等提交前」；
- `module-generator` 的验收清单加一条：「提交前 `git show --stat` 检查文件清单，防止临时文件混入」；
- 页数复核固定用 `md2docx.py`（12pt / 1.5 倍）而不是估字数 —— 这轮又印证了一次：估出来 61 页，
  实测 69 页，误差方向还是"低估"。

## 2026-12-05　教练资质审核（FR-17）：让同一套工单审两个对象

**背景**

§8.3 里"FR-17 教练资质审核流"这条挂了两周：`AuditTargetType.COACH` 枚举早就留了，
`t_coach.status` 也一直参与 `ACTIVE` 判定，但**没有提交入口、没有审核入口** ——
教练是种子数据直接置 `ACTIVE` 的。评委只要问一句"教练怎么入驻"，这个洞就露出来了。

今天的活不是"再造一个审核模块"，而是**证明上一套审核流程真的可复用**。

**AI 生成了什么**

- `CoachBrief` / `CoachGateway` / `CoachReviewMapper` / `CoachGatewayImpl`（与模板审核同构的端口 + SQL）；
- `AuditService` 新增 `submitCoachQualification()` 与 `myQualification()`，`decide()` 加一个 COACH 分支；
- 把 `TemplateAuditedEvent` 泛化成 `AuditDecidedEvent`（带 `targetType`），`AuditNotifier` 按类型分派文案；
- `POST/GET /api/v1/coach/qualification` 两个接口 + 前端「我的模板」页顶部的资质卡片；
- 10 个单测（提交 / 越权 / 已通过 / 审核中 / 空证书 / 通过 / 驳回 / 队列混排 / 两类文案）。

**我改了什么（三处 AI 产出有问题）**

1. **事件字段改名，测试断言没跟着改**。`TemplateAuditedEvent.templateId` 变成 `AuditDecidedEvent.targetId`
   后，编译能过（测试只断言 JSON 字符串），跑出来 1 个失败：`contains("templateId":21)`。
   教训：**载荷里的字段名是契约的一部分**，改名要连断言、文档、前端一起搜。
2. **PowerShell here-string 把反引号当转义符**。patch 脚本里写 `` `coach/application` ``，
   双引号 here-string 把反引号吃掉了，匹配串永远对不上。改用 `write` 工具写脚本（字面量落盘）后一次通过。
   **结论：涉及反引号/`$` 的脚本不要用双引号 here-string 生成。**
3. **文档里的文件数是旧的**。PPT 写"校验 123 个文件"，实际跑出来 186 —— 差了 63 个（这两周新增的端口与实现）。
   这类数字没有任何一处"编译错误"会提醒你，只能靠**每次跑脚本后回填**。
4. **Markdown 的三处结构缺陷，只有渲染才暴露**。导出 PDF 数页数时发现版式突变，回头查：
   §1.6 用例图的代码围栏**没闭合**（其后到文末全被当成代码块）、§3.1 功能结构图同样缺闭合、
   NFR 表头重复了一行；另外 `t_badge` 的 `t_` 被制表符吃掉了（早前某次脚本替换留下的）。
   这类问题在编辑器里几乎看不出来，**必须"导出一次"才算验证过**。

**为什么这样处理**

- 不新建"资质审核模块"：工单表、条件更新、通知事件、待审队列全部复用，
  新增的只有"变更落在哪张表"这一个差异点。**流程相同就不要复制第二份**，
  否则"并发下只处理一次"这类规则迟早只在一处生效。
- `CoachGateway` 端口放在 `admin/domain`，实现放 `admin/infrastructure`：审核模块只声明
  "我要读教练、我要改状态"，不 import coach 的 Service —— 否则 `admin ↔ coach` 会绕成环。
- 状态机只加一条 `PENDING(无工单) → PENDING(有工单)`：初始 PENDING 是注册时就有的状态，
  没有工单就说明"还没提交过"，这个区分让"重复提交 409"的判据变成数据本身，而不是额外的标志位。

**实测（本机 9080 + MySQL 8.0.45）**

| 场景 | 结果 |
|------|------|
| 教练提交资质 | 200 → `PENDING`，工单生成，`canSubmit=false` |
| 重复提交 / 会员调用 | 409 / 403 |
| 管理员队列 | 多一行「李强 / 教练资质 · 6 年从业 · NSCA-CPT 2023」 |
| 通过 | `t_coach.status=ACTIVE`，教练进入 `/coaches` 名录，6 秒内收到「教练资质审核通过」站内信 |
| 驳回后重提 | 理由可从 `GET /coach/qualification` 读到，`canSubmit=true`，重提生成新工单 |

**对 Skill 的改进**

- `module-generator` 验收清单加一条：「跨模块改状态必须走端口（domain 接口 + infrastructure 实现），
  不允许在 A 模块里 import B 模块的 Service」；
- `arch-doc-sync` 验收清单加一条：「文档里的数量声明（文件数 / 接口数 / 用例数 / 页数）必须来自脚本输出，
  改完代码先跑脚本再改文档」；
- `usage-log` 表格补第 13 条。

## 2026-12-08　成就徽章（FR-27）：一个"表已建、代码未接"的低优先级需求

**背景**

§8.3 里最后一条功能性缺口：`t_badge` / `t_member_badge` 两张表从第 6 周就建好了，一直没有代码。
今天把它做完，顺带验证一件一直只写在 ADR 里的事 —— **同一事件能不能被多个消费者各自消费**。

**做了什么**

- 6 条规则做成代码枚举（`BadgeRule`）：首练 / 十次 / 10 吨 / 50 吨 / 连击 7 天 / 覆盖 6 肌群；
  阈值不进数据库，因为"改阈值 = 改行为"，该走代码评审与单测；表里只放文案。
- 结算时机：`notify.session.finished` 事件，**同一个事件挂两个消费者**（训练通知 + 徽章结算），
  各自用 `consume_log.consumer` 独立游标。
- 授予用 `INSERT IGNORE` + `uk_member_badge`：并发下不会双发。
- 获得徽章写 `notify.badge.earned` outbox 事件 → `BadgeNotifier` 发站内信（徽章是"没有反馈等于不存在"的功能）。
- 前端新增第 12 个页面「我的徽章」：未获得的也显示进度条，获奖的显示获得日期。

**发现三个真问题（都不是"AI 写错了"，而是"藏着的约束"）**

1. **消费幂等表的唯一键只有 `event_id`**。文档（§4 数据字典、§6.5）一直写的是 `(event_id, consumer)`，
   DDL 里却是 `UNIQUE KEY uk_event_id (event_id)`。只有一个消费者时完全看不出问题；
   加上第二个消费者后，`badge-award` 永远被判定为"已消费"，徽章一枚也发不出来。
   这是**文档与代码不一致**的典型：纸上设计对、落地漏了一步。V7 迁移改成复合唯一键，并同步修 V1。
2. **测试写死了"今天"**。`WeeklyReportServiceTest.currentWeekIsLive` 硬编码 `2026-12-03`，
   12-05 跑是绿的，12-08 一跑就红 —— 因为那天已经变成"上周"，本来就该落快照。
   改成 `LocalDate.now()`：**测试只要跟时间耦合，就一定会过期**。
3. **`new ObjectMapper()` 序列化 `LocalDateTime` 直接抛异常**，徽章授予了但事件没落库（被 catch 后只记了日志）。
   单元测试里补 `JavaTimeModule` 后才暴露出来 —— 这条以后要写进模块模板的默认依赖。

**实测（本机 9080 + MySQL 8.0.45）**

| 场景 | 结果 |
|------|------|
| 结算前查徽章 | 6 枚全未获得；进度 1/1、10/10、10000/10000、40960/50000、0/7、5/6 |
| 结束一次训练 | 3 枚自动授予（第一步 / 十次打卡 / 十吨俱乐部），未达标的仍是未获得 |
| 消息中心 | 3 条 `BADGE` 通知，正文带徽章名与条件 |
| 消费日志 | `SESSION:21 / badge-award` 与 `BADGE:1:* / badge-notify` 两条独立游标并存 |

**为什么这样设计（答辩可能被问）**

- 不在"记录一组"时判定：那会把 6 条规则摊到每一组上，且"训练中途拿到 10 吨徽章"语义可疑。训练结束是自然的结算点。
- 不发"领取"接口：领取会引入重复领取、补领、撤销三种状态，收益为零。
- 阈值不进库：与 ADR-004（缓存先不启用）同一判断标准 —— 没有真实需求就不抽象。

**对 Skill 的改进**

- `module-generator` 验收清单加：「同一事件挂多个消费者时，必须检查幂等表唯一键包含 consumer」；
- 测试规范加：「不得写死今天的日期；涉及'当前'的断言必须用时钟或 `LocalDate.now()`」；
- 模块模板的 Jackson 配置默认注册 `JavaTimeModule`（事件载荷都带时间）。

---

## 2026-12-08（续）　教练点评（FR-19）：把最后一个高优先级缺口补上

§8.3 只剩基础设施类缺口（在线环境、Redis/MQ、Testcontainers、素材），
但 FR-19「点评与计划调整建议」一直挂在功能清单里、代码却没有 —— 这比"没部署"更危险：
文档说 30 个子功能全实现，演示时点开"点评"却找不到，属于**文档与代码不一致**（−4 分项）。

**设计上值得说的三点**

1. **点评挂在对象上，不挂在人身上**：`target_type = SESSION / PLAN` + `target_id`。
   挂人身上会产生"这条点评说的是哪次训练"的歧义，也做不了"这个动作下次换掉"的定向反馈。
   代价是多态外键 —— 数据库没法保证归属，所以归属校验放到应用层（`CommentTargetGateway`），
   并单独写了"点评别人的记录必须 404"的用例。
2. **先验授权，再验归属**：顺序反了会把"这个对象存不存在"泄露给没授权的人（可拿 ID 探测）。
   这也是 403 与 404 要分开的原因：**403 说"你没权限"，404 说"这东西不是你的"**。
3. **追加写、不可删**：这是全库唯一没有 `deleted` 列的业务表。点评是学员已经收到的反馈，
   删掉会让记录凭空消失；要更正就再发一条。DDL 注释里写了这条理由，免得后人"顺手补个软删除"。

**又抓到两个"编辑器里看不见"的问题**

- **IF-08 被并进了 IF-09**：接口表这一行有 10 个单元格，而表头 6 列。Markdown 渲染只是
  "某列特别宽"，在编辑器里完全看不出来，导出 PDF 才露馅。修完立刻写了
  `arch-doc-sync/scripts/check-md-tables.py`：校验每张表的列数一致性 + 代码块围栏平衡，
  3 秒跑完 —— 这类缺陷以后不会再漏到 PDF。
- **负向用例假通过**：第一次测"点评别人的训练"，随手拿了会话 1，可演示库里 21 个会话
  全是会员 1 的，于是 404 根本没被触发，测试"通过"了。换成不存在的 ID 999999 才真正走到拒绝分支。
  **负向测试最怕的不是写得少，而是写了一个不会失败的负向用例。**

**实测（本机 9080 + MySQL 8.0.45）**

| 场景 | 结果 |
|------|------|
| 授权学员的会话 21 写点评 | 200，落库；`t_outbox` NEW → SENT |
| 重复点评同一记录 | 409（唯一键 coach+target） |
| 评不存在的对象 999999 | 404（归属校验生效） |
| 会员调用写接口 | 403（角色边界） |
| 内容 3 个字 | 400（10 字下限） |
| 学员侧 | `GET /coach/comments/mine` 返回教练姓名、对象类型、评分；消息中心新增 1 条 `COMMENT` |

**对 Skill 的改进**

- 新增 `arch-doc-sync/scripts/check-md-tables.py`：表格列数 + 围栏平衡，提交前跑；
- 测试规范加：「负向用例必须先确认前置条件真的不成立（这次是会话归属），否则是在测试里自欺」；
- 模块模板加：多态对象（target_type/target_id）必须配一个归属校验端口，且校验放在授权之后。

---

## 2026-12-08（三）　计划完成度与动作替换：一个「状态字段从来没人写」的缺陷

这一轮本来是补 FR-12（完成度）与 FR-11（动作替换），结果在写完成度查询时撞到一个更根本的问题。

**缺陷：`t_plan_day.status` 永远是 PENDING**

周报的完成率按 `d.status = 'DONE'` 统计，可全仓**没有任何一处**把它写成 DONE ——
`SessionService.finish()` 只把会话置为 FINISHED 就结束了。演示库里 19 次完成训练、24 个训练日，
完成率却长期是 0。为什么一直没发现？因为演示数据的 19 次训练**全部是自由训练**
（`plan_day_id` 为空），从没走过"从计划开练"这条路径。

修法不是"在周报里兜底算"，而是补上缺失的回写：
`execution` 定义端口 `PlanDayCompletionPort`，`plan` 在 infrastructure 实现，
`finish()` 里在写事件**之前**调用（完成度是事实，通知是派生物，事实先落）。
回写用带条件 UPDATE（`WHERE status = 'PENDING'`），重复结束天然幂等，也不会把 SKIPPED 覆盖成 DONE。

**顺带发现：训练日 ID 没暴露**

`PlanVO.DayVO` 里没有 `id`，可 `POST /sessions?planDayId=` 需要它 —— 也就是说
"从计划进入训练"这条主路径在 API 层面根本走不通，前端只能自由训练。
补上 `id` 之后，计划完成度与"今日训练清单"才真正闭环。

**动作替换（FR-11）的三条硬规则**

1. **只能同肌群**：换成别的肌群不是替换，是重新排计划。原动作也可能已下架 → 拿不到肌群就不放行。
2. **不改训练量**：替换只解决"这个动作做不了 / 器械被占"，顺手改组次会让"我到底练了多少"说不清。
3. **已练过的日子拒绝**：快照按 `dayIndex` 跨周共享，改一处会连历史周次一起改掉 ——
   所以不是"改后续周次"，而是**根本不能改**。第一版错误提示写的就是"请改后续周次"，
   等于给了一个做不到的建议，这轮改成了实话。

**实测（本机 9080 + MySQL 8.0.45）**

| 场景 | 结果 |
|------|------|
| 从计划开练并结束（planDayId=16） | 训练日 PENDING → DONE，完成度 0% → 8% |
| `GET /plans/current/progress` | planned=12 / done=1 / 8%，W1 0/3(FINISHED)、W2 1/3(ONGOING)，时间进度 25% |
| 平板支撑 → 悬垂举腿 | 200，组次 3×45 不变，快照与四周 focus 同步 |
| 深蹲 → 杠铃卧推（跨肌群） | 400「只能替换成同肌群动作：腿部 → 胸部」 |
| 第 1 练（已练过）替换 | 409 |
| 替换成当天已有的动作 | 409 |

**对 Skill 的改进**

- 新增检查项：**新增状态字段必须回答"谁把它写成非初始值"**，否则它只是一列装饰；
- 新增检查项：对外 VO 必须能支撑主路径的参数传递（这次是"要 planDayId 却不给 id"）；
- 错误提示必须与实现一致：写"请改后续周次"之前先确认这个操作真的存在。

---

## 2026-12-08（四）　笔记照片与肌群平衡：三个只有真跑一遍才会暴露的坑

这一轮补 FR-16（训练笔记与照片）、FR-22（肌群平衡），并把 FR-06 的示范素材字段真正对外返回。

**坑 1：`Path.toUri()` 不加尾斜杠 → 上传成功但访问 404**

`LocalPhotoStorage` 写盘没问题（`uploads/session-25/xxx.png` 确实存在），接口也返回 200，
但 `GET /files/session-25/xxx.png` 一律 404。原因是 `UploadResourceConfig` 用
`root.toUri().toString()` 当资源前缀，而 `Path.toUri()` 在**目录还不存在**时不会带尾斜杠，
Spring 于是把它当成"文件前缀"去拼路径。目录是运行时才创建的，所以这个问题在启动日志里完全看不出来，
只有"传完图打不开"才会暴露。修法：拼前缀时显式补 `/`。

**坑 2：multipart 的错误默认全落到 500**

缺 `file` 字段、文件超过容器上限、multipart 格式坏掉 —— 这三种都是**客户端**问题，
却都进了兜底的 `Exception` handler，返回"服务器内部错误"。排查方向直接跑偏（我一开始真去翻后端日志找 bug）。
补了 `MissingServletRequestPartException` / `MaxUploadSizeExceededException` / `MultipartException` → 400 的映射，
并且把容器上限（10MB）故意设得比业务上限（5MB）宽：否则用户看到的是"上传失败"，而不是"照片不能超过 5MB"。

**坑 3：`application.yml` 里出现第二个 `spring:` 顶层键**

往文件末尾追加 `spring.servlet.multipart` 时造出了重复的顶层键，SnakeYAML 直接拒绝解析。
YAML 的重复键不像 JSON 那样"后者覆盖"，而是语法错误 —— 这类错误在编辑器里看不出来，只有启动才炸。

**肌群平衡：不装作懂运动科学**

`GET /stats/muscle-balance` 返回六个肌群的组数占比。三个刻意的选择：

1. **没练的肌群也返回**（`sets = 0`）。只返回练过的，用户永远看不出"我从来没练腿"；
2. **占比按组数算，不按容量**。容量受重量影响，大肌群天然更重，组数才近似"投入了多少"；
3. **基准跟着数据返回**。判定用"六肌群均分 ±50%"，并把这句话写进 `baseline` 字段 ——
   基准是工程上的可用基准，不是训练学标准，不能扣个"你胸练多了"的帽子却不给依据。

**实测（本机 9080 + MySQL 8.0.45）**

| 场景 | 结果 |
|------|------|
| 近 4 周肌群平衡 | 68 组：胸 39.7%(OVER)、腿 25.0%、肩/臂/核心各 11.8%、背 0%(UNDER)，平衡指数 3.4 |
| 上传 PNG（multipart） | 200，`photo_urls` 追加，`GET /files/session-25/xxx.png` → 200 `image/png` 69 字节 |
| 上传 GIF | 400「只支持 JPG / PNG / WebP 图片」 |
| 上传 6MB PNG | 400「照片不能超过 5MB」（容器 10MB 上限没先拦住） |
| 第 6 张照片 | 409「最多 5 张照片，请先删除一张」 |
| 缺 `file` 字段 | 400「缺少文件字段：file」 |
| 外链照片地址 | 400「照片必须先通过上传接口登记」 |

**对 Skill 的改进**

- 静态资源映射必须检查尾斜杠（`toUri()` 的坑），并实测"写入 → 访问"闭环；
- 凡是客户端能预期触发的错误，都要有显式的 400 映射，不能靠兜底 500；
- 配置文件改动后用 `yaml.safe_load` 真解析一次，别靠肉眼看缩进。

---

## 2026-12-08（五）　带训 / 答疑申请：把最后一个功能需求补上

FR-20 是 30 个子功能里最后落地的一个。之前一直没做，理由是"讲不清边界的功能先不做" ——
这一轮把边界定死了，才动手：

**状态机（四态，两个终态）**

`
PENDING ──接单──→ ACCEPTED ──完成──→ COMPLETED
   │                  │
   └──学员撤回──→ CANCELLED ←──学员撤回──┘
`

每次流转都是**带条件的 UPDATE**（WHERE status = 期望值），受影响行数为 0 就 409。
不写"先查后写"：两个人同时点接单，只可能有一个成功。

**四条硬规则**

1. **必须先授权该教练**（403）。没授权就发申请，等于绕过学员自己的隐私开关；
2. **待处理最多 3 条**（409）。否则重复点击就能把教练收件箱刷满；
3. **带训必须给日期，且不早于今天**（400）。答疑不需要日期 —— 这是唯一的类型差异，不值得拆表；
4. **完成必须写回复**（400）。只说"已完成"不给任何说法，对学员等于石沉大海。

**通知：一个通用的一对一事件**

前面几个事件（训练结束、审核结果、徽章、点评）都是"一种语义一个类型"。这次换个思路：
事件类型统一叫 
otify.coach.request，载荷里带 userId 与 eventId，收件人由生产者决定。
接单通知学员、完成通知学员、撤回通知教练，共用同一个消费者 
equest-notify。
幂等仍按 (eventId, consumer) 去重 —— 事件是独立事务的产物，不会互相顶掉。

代价：事件没有独立的领域事件类，eventIdOf(payload) 需要从载荷里读。
好处：以后再加"计划调整建议"这类通知，不用再动路由。

**这一轮撞到的两个坑**

1. **应用层直接注入了 infrastructure 的实现**（为了复用授权计数查询）—— 被分层脚本当场拦下。
   正解是抽一个端口 CoachAuthorizationLookup，把 Mapper 包装成适配器。
   分层脚本的价值就在这：它拦住的不是风格问题，而是"以后换实现要改应用层"的耦合。
2. **模板里插一张卡片，把 -if / -else 从句法上打断了** —— ue-tsc 不报，
   构建时才抛「v-else/v-else-if has no adjacent v-if」。插块之后必须回头确认配对关系。

**实测（本机 9080 + MySQL 8.0.45）**

| 场景 | 结果 |
|------|------|
| 学员发起答疑 | 200，状态 PENDING，类型「答疑」，写 1 条 outbox 事件 |
| 未授权的教练 | 403「请先授权该教练，再发起申请」 |
| 带训缺日期 | 400「带训预约需要选择期望日期」 |
| 教练收件箱 | 200，1 条 |
| 未接单直接完成 | 409「只有已接单的申请才能标记完成」 |
| 接单 / 重复接单 | 200 ACCEPTED / 409「该申请当前状态是「已接单」，不能接单」 |
| 完成并回复 | 200 COMPLETED，回复入库 |
| 撤回 / 再撤 | 200 CANCELLED / 409「已经是「已取消」，无需撤回」 |
| 站内信 | 5 条 
otify.coach.request 全部 SENT，生成 5 条 REQUEST 站内信 |

---

## 写作提醒

- 每一条都要有**"我的修正"**和**"为什么"**，这是评分关注点
- 同一条 Skill 被用多次时，记录 **Skill 版本前后的差异**（体现迭代）
- 可附上 `check-layering.py` 的实际输出作为"校验生效"的证据
