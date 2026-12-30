# 软件体系结构 · 课程大作业

基于「五视图法」的 App 全栈架构设计与实现 —— 任务书见导师下发的《软件体系架构-大作业任务书-2026》。

## 仓库结构

```
.
├── 00-提交清单.md              # 自评表：交付物位置 + 自评分 + 依据
├── 提交说明.md                 # 老师四项提交要求的对照入口
├── 01-架构设计文档/
│   ├── 架构设计说明书.md / .docx / .pdf  # 五视图主文档（69 页，含目录页码）
│   ├── images/fig-*.png        # 渲染后的架构图（20 张）
│   ├── images/fig-*.mmd        # 图的 Mermaid 源文件
│   └── adr/                    # 架构决策记录（9 条）
├── 02-开发Skill/                # AI 开发用 Skill 包（3 个 + 6 个脚本）
│   ├── project-scaffold/       # ① 项目脚手架与规范初始化
│   ├── module-generator/       # ② 业务模块生成 + 分层校验脚本
│   ├── arch-doc-sync/          # ③ 代码 → 文档反向同步
│   └── usage-log.md            # 使用记录（23 条）
├── 03-源码/                     # 后端 + 前端 + OpenAPI + docker-compose
├── 04-演示/                     # 运行流程与测试用例、运行截图（14 张）
└── 05-附录/                     # 选题申报表、调研材料、AI 使用说明与聊天记录
```

## 当前进度

| 交付物 | 状态 |
|--------|------|
| 选题（FitMate 训练计划与执行） | ✅ 已确定 |
| 五视图设计说明书（69 页，含目录页码）+ 9 条 ADR | ✅ 完成 |
| Skill 包（3 个 + 6 个脚本，5 道门禁） | ✅ 完成 |
| 后端 Spring Boot（8 模块 / 59 端点 / 189 单测） | ✅ 完成，测试全绿 |
| 前端 Vue 3（12 个页面 + 1 个公共组件） | ✅ 完成，`vue-tsc` 通过 |
| 数据库（22 表 + V1~V13 脚本 + 差异化种子） | ✅ 完成，空库重建验证 |
| 端到端冒烟 | ✅ 18/18 |
| 运行流程与测试用例文档 | ✅ 完成，截图已补 |
| 运行截图 ≥12 张 | ✅ 14 张（`04-演示/screenshots/`） |
| 在线部署 | ⬜ 未进行（仅本机验证） |
| 演示视频 / 答辩 PPT | — 老师最新口径：不需要（只交截图） |

> 老师四项提交要求 → 见 [提交说明.md](提交说明.md)。

## 工具脚本

```bash
# 分层依赖校验（违反四层架构规则时返回非 0）
python 02-开发Skill/module-generator/scripts/check-layering.py 03-源码/backend/src/main/java

# 扫描代码结构，生成模块清单供文档回填
python 02-开发Skill/arch-doc-sync/scripts/scan-structure.py 03-源码/backend/src/main/java -o structure.md

# 生成项目脚手架 / 结构自检
python 02-开发Skill/project-scaffold/scripts/init-project.py --name <名称> --package <包名> --dry-run
python 02-开发Skill/project-scaffold/scripts/init-project.py --verify
```

## 硬性指标速查

| 指标 | 要求 |
|------|------|
| 一级功能模块 | ≥6（个人）/ ≥7（2 人）/ ≥8（3 人） |
| 复杂度场景 C1–C4 | ≥2 / ≥3 / 4 项全部 |
| ADR | ≥8 条 |
| 说明书篇幅 | 40–70 页 |
| ER 实体 / 数据字典表 | ≥10 / ≥10 |
| 追溯矩阵 | ≥10 条需求 |
| Skill | ≥3 个，每个带可执行资产 |
| 代码量 | 后端 ≥2500 行 或 全栈 ≥4000 行 |
| Git 提交 | ≥25 次，覆盖 ≥6 周 |
| 演示视频 | 5–8 分钟，有口播 |

详细要求与扣分项见 [`00-提交清单.md`](00-提交清单.md) 与任务书。

## 提交约定

- 提交信息使用 Conventional Commits：`feat:` / `fix:` / `docs:` / `refactor:` / `test:` / `chore:`
- 每次提交聚焦单一主题
- **禁止**提交构建产物、依赖目录、明文密钥
- 打包提交用 `git archive`：只导出受版本控制的文件，不含 `node_modules`/`target`/`release` 等构建产物

## 许可证

仅用于课程学习与作业用途。