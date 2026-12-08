# AI 使用说明

> 任务书第十二章**必交项**，未提交直接 **−5 分**。

## 1 使用的工具清单

| 工具 | 版本 / 形态 | 主要用途 | 使用阶段 |
|------|-----------|---------|---------|
| DeepSeek Harness（deepseek-v4 编码智能体） | 会话式 Agent，可读写文件、执行命令 | 生成四层骨架、写文档初稿、跑构建与排错 | 第 3 周起全程 |
| Mermaid（AI 起草 + 人工改语义） | Markdown 内嵌 | 五视图与状态图、时序图 | 第 4–9 周 |
| PowerShell / Maven / npm（非 AI） | 系统自带 | 构建、测试、部署脚本 | 全程 |
| LibreOffice + 自写 `md2docx.py` | 24.x | 把说明书排成 DOCX 再导 PDF 数页，核对"40–70 页" | 第 12 周 |

## 2 AI 生成内容占比（按文件数口径统计）

| 类别 | AI 参与比例 | 说明 |
|------|-----------|------|
| 源码 | 约 75% | AI 按 `module-generator` 的模板生成四层骨架（DO / Mapper / Repository / Service / Controller / VO），业务规则（幂等键、状态迁移、授权三段式、周报建议规则）由我给出规则后与 AI 一起改到能自证；每个文件我都读过并做过至少一次修改 |
| 文档 | 约 70% | 章节结构与表格由模板给定，观点、取舍理由、实测记录来自我自己的推演与执行结果；AI 负责把口述内容写通顺 |
| 图表 | 约 60% | Mermaid 由 AI 起草，语义（依赖方向、状态迁移、参与者）由我逐条核对 |
| 测试用例 | 约 80% | 用例清单由我定（幂等 / 越权 / 状态机 / 过期 / 重复处理），AI 补样板与断言 |

> 口径说明：按"文件是否由 AI 首次产出"统计，再人工核对修正；不是按字符数 —— 按字符数会因为长文件被反复改写而失真。

## 3 至少 3 个「AI 生成但做了修正」的案例

### 案例 1：JaCoCo 覆盖率报告一直是空的

**AI 初版**（诊断结论）

```xml
<!-- 认为是 surefire 覆盖了 argLine，于是往配置里再补一次 -->
<configuration>
  <argLine>${argLine} -Dfile.encoding=UTF-8</argLine>
</configuration>
```

**我的终版**

```powershell
# 真正原因是：JaCoCo agent 无法写入含中文的路径，失败时不报错、只是不产出 jacoco.exec
cmd /c mklink /J C:\fm-backend "C:\Users\35909\Desktop\软件体系结构\03-源码\backend"
cd C:\fm-backend; mvn test   # 报告生成在 target/site/jacoco/index.html
```

**为什么改**：AI 的第一假设（argLine 被覆盖）只解释了一半现象。我把 `mvn -X` 的 agent 参数复制到 `$env:TEMP` 手工跑，才发现同一个 agent 在 ASCII 路径下能写出 `jacoco.exec`，在中文路径下静默失败 —— 这是工具的路径编码缺陷，不是我的配置错误。**教训：当"配置改了没反应"时，先证明工具本身在最小例子上能工作。**

**对 Skill 的改进**：在 `module-generator` 的验收清单里加了一条「覆盖率报告必须能打开，`jacoco.exec` 存在且 > 0 字节」，并把该坑写入 `02-开发Skill/usage-log.md` 第 11 条。

### 案例 2：审核状态机画了 6 个状态，代码只有 4 个

**AI 初版**（文档里的状态机）

```mermaid
stateDiagram-v2
  [*] --> 草稿
  草稿 --> 待审核
  待审核 --> 已通过
  已通过 --> 已上架
  已上架 --> 已下架
  已下架 --> 待审核: 申诉重审
```

**我的终版**

```mermaid
stateDiagram-v2
  [*] --> 草稿DRAFT
  草稿DRAFT --> 待审核PENDING
  待审核PENDING --> 已上架PUBLISHED
  待审核PENDING --> 已驳回REJECTED
  已驳回REJECTED --> 待审核PENDING
```

**为什么改**：AI 把"通过"和"上架"拆成两步，但实现上审核通过就在同一个事务里把模板置为 `PUBLISHED`；"下架 → 申诉重审"根本没有接口。**文档比代码多两个状态，就是评审最爱的"文档与代码不一致"（−4）。** 终版改成 4 个状态，并把 `OFFLINE` 明确写成"枚举已留、接口未实装"，同时记进说明书 §8.3 未完成项 —— 承认没做，比画一个假状态机安全。

**对 Skill 的改进**：`arch-doc-sync` 脚本增加了"状态机状态名 vs 数据库枚举值"的对照检查项。

### 案例 3：重复消费用 Redis 去重

**AI 初版**

```java
// 消费前先 SETNX，成功才处理
if (redis.setIfAbsent("consume:" + eventId, "1", Duration.ofHours(24))) {
    handle(event);
}
```

**我的终版**

```java
// 唯一键落库，重复插入即跳过；可查、可追溯、不依赖中间件
try {
    consumeLogMapper.insert(new EventConsumeLog(eventId, consumerName));
} catch (DuplicateKeyException e) {
    log.info("事件已消费，跳过 eventId={} consumer={}", eventId, consumerName);
    return;
}
handle(event);
```

**为什么改**：本项目**没有部署 Redis**（ADR-004 只做了设计预留），AI 却按"有 Redis"写代码，这会直接导致启动即失败或去重失效。改成 `t_event_consume_log(event_id, consumer)` 唯一键后：① 不引入新中间件；② 能直接 `SELECT` 出"哪个事件被谁消费过"，答辩演示可查；③ 与 Outbox 的重试语义天然配合。**这也是"架构约束要写进 Skill 的强制条款，否则 AI 会凭习惯选型"的实例。**

**对 Skill 的改进**：`module-generator` 的「强制约束」增加"未在 ADR 中启用的中间件不得出现在代码里"。

### 案例 4：前端隐藏按钮当成权限控制

**AI 初版**：菜单按角色过滤，接口不做二次校验（"反正按钮看不见"）。

**我的终版**：`AuthorizationService.requireScope` 在 application 层做角色 → 资源归属 → 授权关系三段判定，未授权统一 403 且不区分"不存在/无权"；前端过滤只作为体验优化。

**为什么改**：用 Postman 直接调接口就能绕过前端，这是最典型的越权（NFR-04 零容忍）。**验收方式**：会员令牌调教练接口必须 403 —— 这条已写进 §7.9 的实测记录，答辩时可以现场演示。

### 案例 5：页数靠"字数除以每页字数"估算

**AI 初版**：用"字符数 ÷ 1108"估算说明书 **61 页**，直接写进提交清单。估算过程看起来有依据（每页 1108 字 × 每行字数），但从没被验证过。

**我的终版**：写了个 `md2docx.py`（放在 `arch-doc-sync/scripts/`，成为 Skill 的可执行资产），把 Markdown 按固定参数排成 DOCX 再导 PDF 数页：当前终稿排版（A4 / 11pt / 1.4 倍行距）是 **61 页**；更紧凑的 10.5pt / 1.2 是 **51 页**。两个数都写进清单，并注明排版参数 —— 页数是量出来的，不是估出来的。

**为什么改**：估算差 8 页（61 → 69），而且差的方向恰好是"往少了报"，一旦真实值越过 70 就会直接丢分。评审按自己的排版导出也可能得到完全不同的页数；**能实测的就不要估算**，并把参数（字号、行距、页边距）写清楚，别人才能复现。

## 4 声明

本人在此声明：

1. 核心架构决策（技术选型、模块划分、数据模型、一致性方案等）由本人独立做出，并有对应的 ADR 记录论证过程；
2. 本人理解并能解释全部提交代码，包括 AI 参与生成的部分；
3. AI 生成内容已经过人工审查与修正，未整段复制他人或 AI 内容而未标注；
4. 未虚构部署地址、演示数据或压测结果 —— 说明书 §7.9 明确标注"服务器部署尚未进行"，只提供本机可复现的证据。

签名：____________　　日期：____________

## 5 与 Skill 包的对应关系

| 环节 | 使用的 Skill | 使用记录位置 |
|------|------------|-------------|
| 项目初始化 | `project-scaffold`（`init-project.py`） | `02-开发Skill/usage-log.md` 第 1、2 条 |
| 业务模块生成 | `module-generator`（`check-layering.py` + 四层模板） | 同上第 3、4、7、9 条 |
| 文档同步 | `arch-doc-sync`（`scan-structure.py`） | 同上第 5、6、8、10、11 条 |

> 本文件与 `02-开发Skill/usage-log.md` 需相互印证，不要出现"一处写用了、另一处没有记录"的矛盾。