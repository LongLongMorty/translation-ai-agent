# 软件体系结构大作业交付物清单

> 项目：智能翻译助手（translation-ai-agent）—— 基于 AI Agent 与大模型的翻译应用系统  
> 课程：软件体系结构（2026 秋） · 北京理工大学计算机学院  
> 小组：【待填：第 X 小组 / 成员名单见 10-小组分工表模板】  
> 版本：v1.0（2026-12-25）

本目录为《软件体系结构-小组大作业》要求的全部交付文档源稿（Markdown）及生成物（Word / PPTX / 图表 / 截图）。文档与代码、测试结果保持一致，未执行或需由小组在真实环境完成的部分以 `【截图占位：编号】` / `【待填：…】` 明确标注。

## 一、交付物索引

| 编号 | 文件（Markdown 源稿） | Word 生成物 | 对应作业要求 |
| --- | --- | --- | --- |
| 01 | `01-需求文档.md` | `01-需求文档.docx` | 需求文档（需求分析） |
| 02 | `02-设计文档-架构设计.md` | `02-设计文档-架构设计.docx` | 设计文档 · 架构设计 |
| 03 | `03-设计文档-功能设计.md` | `03-设计文档-功能设计.docx` | 设计文档 · 功能设计 |
| 04 | `04-软件体系结构分析与评估.md` | `04-软件体系结构分析与评估.docx` | 体系结构分析与评估（详细过程） |
| 05 | `05-源码结构文档.md` | `05-源码结构文档.docx` | 源码结构文档（截图 + 文字说明） |
| 06 | `06-Docker部署文档.md` | `06-Docker部署文档.docx` | Docker 部署文档（截图 + 文字说明） |
| 07 | `07-华为云部署文档.md` | `07-华为云部署文档.docx` | 云端部署文档（截图 + 文字说明） |
| 08 | `08-汇报PPT大纲.md` | — | 总结汇报 PPT（内容源稿） |
| — | `软件体系结构大作业汇报.pptx` | — | 最终 PPT（由大纲生成，可直接编辑） |
| 09 | `09-录屏与答辩脚本.md` | — | 15 分钟录屏脚本 + 20 分钟答辩提纲 |
| 10 | `10-小组分工表模板.md` | — | 团队分工与工作量记录（模板） |
| 11 | `11-VMware虚拟机交付说明.md` | — | VMware 虚拟机配置、账号、验证记录与 OVA 导出说明 |
| — | `README.md` | — | 本清单 |
| — | `assets/diagrams/*.png` | — | 架构图 / Agent 流程图 / 部署拓扑图 / ER 图（嵌入 Word 与 PPT） |
| — | `assets/screenshots/*.png` | — | Apple 风格新界面实测截图：`ui-home.png`（首页浅色，华为云公网重拍）、`ui-home-dark.png`（首页深色，华为云公网重拍）、`ui-agent-initial.png`（初始空状态）、`ui-agent-llm-result.png`（真实大模型 翻译+评估）、`ui-agent-result.png`（翻译+润色）、`ui-agent-detect.png`（真实大模型语言检测）、`ui-agent-cloud.png`（华为云 ECS 公网真实大模型任务，已嵌入 07 文档步骤 6 HW-04）、`cloud-document.png`（华为云 ECS 公网文档翻译页 `test.docx` 已完成，已嵌入 07 文档 6.3）、`hw-01-ecs-info.png` / `hw-01-ecs-running.png`（ECS 实例信息与运行概览，已嵌入 07 步骤 1）、`hw-02-security-group.png`（安全组入方向规则，已嵌入 07 步骤 2）、`hw-03-docker-version.png`（ECS 终端 Docker 26.1.3，已嵌入 07 步骤 3） |

> 说明：按照 RePPIT 过程文档约定，中间的调研/方案/计划文档位于 `docs/reppit/assignment-agent-upgrade/`，属于过程记录，是否纳入最终提交由小组决定。

## 二、作业要求映射（PDF《软件体系结构-小组大作业》）

| 作业要求（PDF 页码） | 本项目的落实 |
| --- | --- |
| 题目三选一：基于 AI Agent、大模型相关的应用系统开发（P2，+5%） | 自研翻译 Agent：统一 LLM 客户端 + function calling 编排循环 + 7 个平台工具 + 任务/步骤记忆 + 无 Key 规则降级；同时保留原有翻译/RAG/术语/质量/支付等业务能力 |
| 开发语言 Java/Go/Python 等（P5） | Java 21、Spring Boot 3.5.6、Maven |
| 需求分析（P7） | `01-需求文档.md`（用户、场景、FR/NFR、验收标准） |
| 软件体系结构设计（P7） | `02-设计文档-架构设计.md`（分层架构、4+1 视图、Agent 架构、ADR） |
| 体系结构分析与评估，给出详细过程（P7） | `04-软件体系结构分析与评估.md`（场景法 + 轻量 ATAM：效用树、场景、敏感点/权衡点/风险、改进） |
| 软件详细设计（P7） | `03-设计文档-功能设计.md`（Agent 编排时序、工具契约、状态机、数据表、接口、既有模块设计） |
| 代码开发（P7） | `src/main/java` 261 个源码文件；新增 37 个 Agent 相关 Java 类（`service/agent` 21 个 + 服务/接口/数据模型 16 个）；35 个单元测试全部通过 |
| 总结汇报 PPT（P7、P14） | `08-汇报PPT大纲.md` + `软件体系结构大作业汇报.pptx`（重点：AI Agent 设计、封装、部署） |
| 文档：需求/设计/源码结构/Docker 部署/云端部署（P9） | 01~07 号文档；截图占位与操作步骤见各文档“截图清单” |
| VMware 虚拟机（IDE + 工程 + Docker 环境，密码 123456）（P8） | **已在本机 VMware 中完成**（`D:\vm\morty.vmx`，Ubuntu 20.04.6 LTS，登录 `morty / 123456`）：JDK 21 + Maven 3.9.16 + IntelliJ IDEA 2025.3（桌面含启动器与“打开项目 translation-ai-agent”快捷方式）+ Docker 28.1.1/Compose v2.35.1；项目位于 `/home/morty/translation-ai-agent`，`.env` 为本地测试配置（无真实密钥）；桌面「部署配置文档与截图」含 05/06/07 Word、HW 截图、配置文件与部署说明；已实测 `mvn test` 35/35 通过、`docker compose up -d --build` 4 容器 healthy、`/actuator/health` UP、演示账号 `13900000001 / test123456` 可用（5000 点）；已导出 OVA：`E:\translation-ai-agent\vm-export\translation-ai-agent-ubuntu20.04.ova`（16.43 GB，SHA-256 `AC879BFCE1942FBD1AD8D573BFEAC5C92B2E0F2FC576C00E6B3CB6B1990C459A`）；详见 `11-VMware虚拟机交付说明.md` |
| 15 分钟录屏（源码打包、Docker 镜像生成与发布、功能操作、部署配置管理）（P8） | `09-录屏与答辩脚本.md`（分镜、命令、时长、备用方案） |
| 汇报 20 分钟，重点讲关键技术设计、封装、部署（P14） | `08-汇报PPT大纲.md`（18 页，时间分配）+ `09` 的答辩问答准备 |
| 团队 3~5 人分工（P6、P13） | `10-小组分工表模板.md`（待填成员信息） |

## 三、待小组补充的材料（不阻塞代码与文档）

1. **小组成员信息**：姓名、学号、角色/分工、组号、封面模板（如有）。用于替换 `【待填】` 并补全 Word 封面与 PPT 首页。
2. **截图**：源码结构（IDEA 项目树/关键类）、Docker 构建与运行（`docker compose up --build`、`docker images`、`docker compose ps`、页面访问）、华为云 ECS 控制台（实例、安全组、SSH 部署）——功能侧已在华为云 ECS 实测通过（见第五节与 `07` 文档），控制台类截图（HW-01/02/05）需小组登录控制台后补齐；各文档“截图清单”已标注。页面实测截图已提供 `ui-agent-cloud.png`。
3. **大模型 API（已配置并实测）**：已通过环境变量接入 OpenAI 兼容端点，并按用途分离模型：`DASHSCOPE_MODEL=deepseek-v4.1-flash-1017`（在线翻译/润色/质量评估等普通 LLM 能力），`DASHSCOPE_AGENT_MODEL=deepseek-v4.1-flash-1214`（Agent 编排，任务 `model` 实测）；真实 function calling、在线翻译页面、引擎失败不扣点均已验证（见第四节与 `03/04/07` 文档）；换回 DashScope 只需改环境变量。**真实密钥不写入仓库**（`配置.txt` 已被 `.gitignore` 忽略）。
4. **录屏与演讲**：按 `09-录屏与答辩脚本.md` 实际操作录屏；PPT 可按需微调后于 2026-12-27 20:00 前发送至 `ronbit@163.com`。

## 四、重新生成 Word / PPT / 图表

```bash
# 安装生成依赖（Python 3.12）
python -m pip install python-docx python-pptx matplotlib pillow

# 生成图表 → deliverables/assets/diagrams/*.png
python scripts/build_diagrams.py

# 生成 Word 文档（读取 deliverables/*.md）
python scripts/build_deliverables.py

# 生成汇报 PPT
python scripts/build_ppt.py
```

> 已生成的 `.docx` / `.pptx` 位于 `deliverables/` 根目录；修改 Markdown 后重新执行上述脚本即可刷新。截图与小组信息更新后建议重新生成。

## 五、已验证与待补充项（截至 2026-12-26）

| 验证项 | 结果 |
| --- | --- |
| `mvn test`（JDK 17 覆盖 release 编译验证；代码无 Java 21 专属 API） | 35 个测试全部通过（8 个测试类） |
| 本地 MySQL 8 执行 `database/01~04` 脚本 | 全部成功（25 张基础表 + 4 个视图） |
| 本地启动应用（`prod` profile）+ Actuator | `/actuator/health` 返回 `{"status":"UP"}`，`/actuator/prometheus`、`/actuator/metrics` 200 |
| 本地 Agent 接口冒烟（无 `DASHSCOPE_API_KEY` → 规则降级） | 翻译+评估、语言检测、术语检索、点数查询、润色、历史、越权校验、SSE 事件均通过 |
| Playwright 访问 `/agent` 页面并执行任务 | 页面无 JS 报错，7 个步骤与最终答复正常渲染，已保存截图 `assets/screenshots/ui-agent-*.png` |
| **真实大模型路径**（OpenAI 兼容端点，`fallback=false`；`DASHSCOPE_MODEL=deepseek-v4.1-flash-1017` 在线翻译 / `DASHSCOPE_AGENT_MODEL=deepseek-v4.1-flash-1214` Agent） | 点数查询 4 步/约 2.6s；翻译+评估 7 步/约 8~10s，模型自主规划 `translate_text → assess_quality`，`assess_quality` 返回大模型四维评分（`degraded=false`）；语言检测经 LLM 返回 `fr`；`add_terminology` 新增后 `search_terminology` 命中 1 条；翻译+润色 7 步；在线翻译 `QWEN` 日志确认 `model=deepseek-v4.1-flash-1017`；Playwright 页面截图 `assets/screenshots/ui-agent-llm-result.png`，无 JS 报错 |
| **在线翻译缺陷修复验证**（2026-12-25 云端实测） | `/translate`、`/translate/batch`（改为调用真实 `/api/translation/batch-translate` 且模板布局修复）、`/document` 引擎下拉统一 `QWEN`/`ALIBABA_CLOUD`、字段改为 `translationEngine`；`/translate` 真实译文 1.4s、批量 2 条成功、`/translate/batch` 页面 200；`ALIBABA_CLOUD` 未配 AK 时明确提示失败且 `usedPoints=0`、余额不变；伪造 `userId=1` 仍只扣当前登录用户 |
| **文档翻译导出修复**（2026-12-25 云端实测） | 首页“文档翻译”标签页与 `/document` 页的“下载译文/下载原件”改走后端流式代理 `GET /api/document/download/{id}`、`GET /api/document/download-original/{id}`（替代指向容器内 `minio:9000` 的预签名 URL）；实测首页下载译文 `translated_test.docx`（11488B）、原件 `test.docx`（13591B=原文件大小）；`/document` 页“下载结果/下载原件”同样成功且轮询不再关闭正在展开的下拉菜单；未登录访问下载接口 401 |
| `docker compose config` | 4 个服务（mysql/redis/minio/app）解析成功；`minio` 服务已切换为 S3 兼容的 `rustfs/rustfs:latest`（MinIO 官方 Docker Hub 镜像已下架；应用仍用 MinIO Java SDK，无代码改动） |
| **华为云 ECS 实际部署**（Huawei Cloud EulerOS 3.0 x86_64，2 vCPU / 4 GiB，Docker 26.1.3 + Compose v2.27.0） | `docker compose up -d --build` 构建成功（构建参数 `MAVEN_MIRROR_URL=https://repo.huaweicloud.com/repository/maven/`）；4 容器全部 `healthy`（`translation-app` 镜像 `translation-ai-agent:1.0.0`、`translation-minio` 为 `rustfs/rustfs:latest`、`translation-mysql`、`translation-redis`）；`/actuator/health` 返回 `{"status":"UP"}`，`/actuator/metrics`、`/actuator/prometheus` 均 200；日志显示 `MinioConfig - 已创建 MinIO 桶: translation-dev`（RustFS 与 MinIO SDK 兼容） |
| **云端真实大模型 + 公网页面**（`http://<ECS 公网IP>:7002`） | 注册/登录、7 个工具、Agent 任务（`COMPLETED`、`fallback=false`、`deepseek-v4.1-flash-1214`、7 步 `translate_text → assess_quality`、约 8s、tokens 约 6.2k~6.8k）、文档翻译端到端（上传 TXT → RustFS → 异步翻译 → `COMPLETED` → `/api/document/download/{id}` 200 且返回中文译文）全部通过；Playwright 访问公网 `/agent` 页面无 JS 报错，截图 `assets/screenshots/ui-agent-cloud.png` |
| **Apple 风格界面 + 深浅主题 + 翻译历史真实数据**（2026-12-25 云端实测） | 全站 Apple 风格设计系统并支持浅色/深色主题切换（`#themeToggleBtn`，`data-theme=dark` + `localStorage.appleTheme` 持久化，刷新后保持；移动端 390px 折叠菜单内可用）；`/history` 接入 `GET /api/translation/history`：演示账号 28 条记录、关键词筛选、详情弹窗、重新翻译、删除均正常；其他账号访问本人记录返回 400 且历史为空、未登录 401；`/`、`/agent`、`/translate`、`/document`、`/terminology`、`/quality`、`/membership`、`/profile`、`/chat`、`/translate/batch`、`/history` 浅色/深色主题均无 JS 报错；交付截图按最新界面重拍，Word/PPT 已重建 |
| **AI 智能体按钮/提示修复**（2026-12-25 云端实测） | 修复 `showToastSafe` 误用 `window.Utils` 导致提示静默（`const Utils` 不挂载 window；同源修复 history/batch-translate/首页下载失败提示）；未登录点击“交给 Agent 处理”弹出提示并打开登录框，Token 过期（401）提示重新登录并恢复按钮，未登录访问 `/agent` 无 401 请求；快捷按钮填充、新会话、刷新历史、历史详情、入参折叠均正常；`base.html` 栅格加 `mx-0` 修复全站移动端 12px 横向溢出（390px 下 `scrollWidth=clientWidth=390`） |
| **AI 智能体快捷按钮选中态修复**（2026-12-25 云端实测） | 5 个快捷示例按钮统一 `.prompt-chip` + `.active` 选中态：初始第 1 个（翻译 + 质量评估）蓝色高亮；点击“翻译 + 润色 / 语言检测 / 术语检索 / 点数查询”后仅被点击按钮变蓝（其余灰色）并填充输入框，`aria-pressed` 同步；手动修改输入取消高亮、输入与示例完全一致时自动高亮；“新会话”重置为第 1 项；浅色/深色主题、390px 移动端均正常，`page_errors=[] console_errors=[]` |
| **全站前端巡检与修复**（2026-12-25 云端实测） | 27 个路由桌面浅色/深色 + 移动端 390px + 未登录全部无 JS/控制台报错（仅无效订单号 400 为预期）；修复 `document`/`moments`/`history`/`batch`/首页 Toast 误判（`window.showToast`/`window.Utils`）、`/translate` 重复 id、全局表单处理器禁用 JS 表单按钮、未登录 401 请求与移动端 12px 溢出；个人资料/密码/统计接入真实接口（`/api/user/profile`、`/api/user/password`、`/api/statistics/overview`）；系统设置偏好应用到翻译/批量/文档/首页；术语库实现编辑与 CSV/JSON 导入导出；`/quality` 重定向至首页真实评估、`/moments` 改为说明页；新增 `/help` `/about` `/contact` `/api-docs` `/api-keys` `/feedback` 6 页，原 6 个 500 路由返回 200；`mvn test` 35/35 通过 |
| **前端第二轮加固**（2026-12-26，本机 `mvn -B -Djava.version=17 test`） | `layout/base.html` 的 `Utils` 新增 `escapeHtml` / `parseLocalDateTime` / `formatDateTime` / `extractErrorMessage` / `clearAuthState` / `streamSse`（Bearer 鉴权 SSE）；`showToast` 改为安全 DOM 构建（`textContent`）；`/chat`、首页客服对话改用 `Utils.streamSse`；`/agent` 历史分页与请求竞态保护；首页/翻译/批量/文档/历史/术语/资料/统计/会员/订单/支付等页面统一 `authorizedFetch`、错误信息提取、内容转义、Safari 兼容时间与 401 状态清理；会员订单价格统一 49/139/299 元；Mock 支付链接支持 `app.base-url` 回退 `app.baseUrl`（默认 `http://localhost:7002`）；首页/设置/关于显示当前模型名；`/api-keys` 改名“API 调用说明”；删除未使用的 `sidebar.html`、`quality.html`；`mvn test` 35/35 BUILD SUCCESS；2026-12-26 已同步重新部署华为云 ECS：`app` 镜像重建成功（36s）、4 容器 healthy、`/actuator/health` UP、20 个路由 200、登录后 13 个页面 Playwright 无 JS/控制台报错、新 `Utils` 标记与“API 调用说明”生效、会员价 49/139/299 生效、真实模型 `deepseek-v4.1-flash-1214` 查询点数 4 步 `COMPLETED`（`fallback=false`，422 点不变）；VM 未重新部署 |
| 尚待小组补充 | 华为云截图 HW-01/02/03/04、公网首页/文档翻译截图均已补齐并嵌入 `07-华为云部署文档`；VMware 虚拟机（`morty`）已搭建并导出 OVA。其余尚缺：小组成员/分工信息（含封面与分工表 `【待填】`）；15 分钟录屏；最终 PPT 封面信息与提交（12-27 20:00 前发 `ronbit@163.com`）；可选 HW-05（SWR） |
