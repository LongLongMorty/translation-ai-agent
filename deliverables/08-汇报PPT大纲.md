# 智能翻译助手（translation-ai-agent）总结汇报 PPT 大纲

| 项目 | 内容 |
| --- | --- |
| 课程 | 软件体系结构（2026 年秋季学期） |
| 汇报时长 | 20 分钟（页码时间分配见各页） |
| 重点依据 | PDF 第 14 页：“汇报的重点在 AI Agent、LLM、Serverless、微服务等关键技术的设计、封装、部署等环节，业务功能可以少说些” |
| 配套文件 | `软件体系结构大作业汇报.pptx`（由 `scripts/build_ppt.py` 按本大纲生成，可直接在 PowerPoint 中编辑） |

> 配色建议：主色深蓝 `#1E3A8A`、强调色紫色 `#7C3AED`、成功绿 `#16A34A`、警示橙 `#EA580C`；字体优先“微软雅黑”。每页控制 5~7 行要点，详细讲解放备注（PPTX 备注区已写入讲解词）。

---

## Slide 1 封面（0:00–0:30，30s）

- **标题**：智能翻译助手（translation-ai-agent）
- **副标题**：基于 AI Agent 与大模型的翻译应用系统 —— 需求、架构、Agent 设计、封装与部署
- **信息**：软件体系结构 · 小组大作业 · 第【待填】小组 · 成员【待填】 · 2026 年 12 月
- **讲解词**：各位老师、同学好，我们小组的选题是“基于 AI Agent、大模型相关的应用系统开发”。我们用自研的翻译 Agent 把大模型、工具调用和既有翻译平台结合起来，下面从选题、架构、Agent 设计、封装、部署与评估几个方面汇报。

## Slide 2 汇报目录（0:30–0:50，20s）

- 选题背景与需求分析
- 系统架构与 AI Agent 设计
- LLM 封装、降级与可观测
- 体系结构评估（场景法 + 轻量 ATAM）
- Docker 容器化与华为云部署
- 测试验证、演示与总结
- **讲解词**：20 分钟汇报分五个部分，重点放在 Agent 的设计、封装和部署。

## Slide 3 选题背景、目标与范围（0:50–1:50，1min）

- 背景：传统机器翻译缺乏规划/工具协作与过程可追踪；通用 LLM 缺少业务工具与工程化
- 题目：PDF 任务一（AI Agent、大模型相关应用系统开发）
- 目标：① 可规划、会调工具、可追踪的翻译 Agent；② 复用既有翻译/文档/对话/术语/质量/支付能力；③ 可 Docker/华为云部署；④ 无 Key 时规则降级，演示不依赖外网
- 范围：新增 Agent 子系统 + 容器化 + 文档，不混做微服务/Serverless（三选一明确方向）
- **讲解词**：我们的目标不是简单调用大模型，而是让系统能把用户任务拆成多步工具调用，并把每一步记录、展示、可降级。

## Slide 4 团队分工与协作（1:50–2:30，40s）

- 团队角色与分工表（【待填：组长/成员姓名、学号、任务】）
- 协作方式：Git 分支/提交、模块化开发、阶段性验证（测试 + 本地冒烟 + 文档同步）
- 产出物：代码（263 个 Java 文件）、10 份文档、Word/PPTX、图表与截图
- **讲解词**：项目由【人数】人完成，分工覆盖后端 Agent、前端页面、容器化与云端、文档与汇报；所有阶段都留下了可复现的验证证据。

## Slide 5 需求分析：用户与典型场景（2:30–3:45，1min15s）

- 用户角色：注册用户（翻译/术语需求）、开发者/评审者、运维人员
- 核心 Agent 场景：一句话完成“翻译 + 质量评估”；翻译 + 润色；语言检测；术语检索/新增；点数查询；无 Key 降级演示
- 关键非功能需求：可用性/降级、安全隔离、可测试、可部署、可观测
- **全站前端巡检（2026-12-25）**：逐页检查 27 个路由（桌面浅色/深色 1440px、移动端 390px、登录/未登录）；修复 Toast 反馈、重复 id、未登录 401、全局表单按钮禁用、移动端横向溢出；个人资料/统计/系统设置/术语库（编辑 + CSV/JSON 导入导出）接入真实接口；新增帮助/关于/联系/API 文档/鉴权说明/反馈 6 个页面；`/quality` 重定向到首页真实质量评估标签页；`mvn test` 35/35 通过
- 验收标准：35 个单元测试通过；`/agent` 页面完成 7 步任务；Compose 一键部署；ECS 公网可访问
- **讲解词**：需求重点不是页面数量，而是“自然语言 → 规划 → 工具 → 结果 → 步骤可追踪”的闭环；同时要求无密钥也能稳定演示。

## Slide 6 总体架构（3:45–5:15，1min30s）

- **配图**：`assets/diagrams/architecture.png`（总体架构图）
- 分层：接入层（鉴权/统一响应）→ Controller（12 个）→ 业务服务层（既有服务 + AgentService）→ Agent 能力层（`service/agent`）→ JPA/基础设施
- 核心组件：`AgentOrchestrator`、`DashscopeChatClient`、`AgentToolRegistry` + 7 工具、`RuleBasedPlanner`、`agent_tasks/agent_steps`
- 既有能力：文本/文档/对话翻译、术语库、质量评估/润色、认证、点数/会员/支付
- 基础设施：MySQL 8、Redis、S3 兼容对象存储（应用用 MinIO SDK；Compose 中为 RustFS）、RocketMQ（可选）、OpenAI 兼容大模型端点（默认 DashScope）/ 阿里云 MT（可选）
- **讲解词**：架构上我们保持单体分层，把 Agent 做成独立的可插拔子系统；Controller 薄、Service 复用、工具层封装外部能力，数据层新增两张表记录过程。

## Slide 7 核心技术 1：AI Agent 编排设计（5:15–7:15，2min）

- **配图**：`assets/diagrams/agent-loop.png`（Agent 编排循环图）
- 循环：`规划 → 工具调用 → 观察结果 → 继续推理/收敛`，最多 6 步（`app.agent.max-steps`）
- 入口：`POST /api/agent/tasks`（同步）、`GET /api/agent/stream`（SSE：plan/tool_call/tool_result/final/error）
- 记忆：`sessionId` 维度的最近 10 条完成任务注入上下文（截断 500/800 字符）
- 可追踪：`agent_tasks`（状态/工具/模型/Token/耗时/降级）+ `agent_steps`（步骤类型/工具名/入出参/耗时）
- 系统 Prompt 约束：必须调用工具获取事实性结果、不得编造、多步任务、最终中文总结
- **讲解词**：这是本次改造最核心的部分。Agent 不是单轮问答：它拿到用户指令后，由大模型选择工具和参数，工具执行结果以 role=tool 回填，模型继续推理，直到给出最终答复；每一步都落库并通过 SSE 或页面时间线展示。

## Slide 8 核心技术 2：工具协议与封装（7:15–8:45，1min30s）

- **配图**：工具清单表 / `AgentTool` 接口代码截图（可放 `src-05-tool-protocol.png`）
- 工具协议：`name()`、`description()`、`inputSchema()`（JSON Schema）、`execute(ctx, input) → Map`
- 注册表：Spring 自动收集 `List<AgentTool>`，生成 OpenAI `tools` 定义；新增工具只加 1 个类（0 控制器改动）
- 7 个工具（全部复用既有 Service）：`translate_text`、`detect_language`、`search_terminology`、`add_terminology`、`assess_quality`、`polish_text`、`get_points`
- 隔离与安全：`AgentContext` 由服务端构造（不信任模型传入用户身份）；术语/任务按用户隔离；单工具异常以 `{"error":...}` 观察返回，不中断任务
- 兜底设计：无 Key 时 `translate_text` 选 `MOCK`；点数不足自动匿名重试；质量评估不可用时本地启发式
- **讲解词**：工具层是封装的边界：业务能力被声明为有 Schema 的函数，大模型按协议调用；编排器只关心状态机和持久化，不关心具体业务，因此新增工具几乎零改动。

## Slide 9 LLM 接入与统一客户端封装（8:45–9:45，1min）

- `DashscopeChatClient`：基于 WebClient + Jackson（无新增 Maven 依赖），复用 `ai.dashscope.*`（base-url 可覆盖 → 兼容 OpenAI 端点）
- 协议要素：`messages`（system/user/assistant(tool_calls)/tool）、`tools` + `tool_choice=auto`、响应解析（content / tool_calls / usage / finish_reason）、超时 60s、4xx/5xx/超时统一 `AgentLlmException`
- 采用理由（ADR-01）：现有工程无 DashScope ChatModel 实现；自研可控、可单测、不动既有 4 处调用；后续可平滑迁移到 Spring AI ChatClient
- 测试覆盖：请求体/响应解析/配置判断 6 个单测
- **讲解词**：封装上我们做了一个统一的 OpenAI 兼容客户端，既能对接通义千问 `qwen3-max`，也能通过环境变量切换其他兼容端点；所有异常统一成一种类型，编排器据此决定降级。

## Slide 10 降级策略与可观测性（9:45–11:00，1min15s）

- **配图**：降级矩阵表 + 页面截图 `assets/screenshots/ui-agent-llm-result.png`（真实大模型 翻译+评估）、`ui-agent-result.png`（真实大模型 翻译+润色）
- 双路径均已实测：模型按用途分离 —— 在线翻译等普通 LLM 能力用 `DASHSCOPE_MODEL=deepseek-v4.1-flash-1017`，Agent 编排用 `DASHSCOPE_AGENT_MODEL=deepseek-v4.1-flash-1214`（`fallback=false`，7 步，模型自主规划 `translate_text→assess_quality`、`polish_text`、`add_terminology`）；无 Key 时走规则降级
- 在线翻译页面修复：`/translate`、`/translate/batch`（已接真实批量接口）、`/document` 引擎下拉统一 `QWEN` / `ALIBABA_CLOUD` 且字段改为 `translationEngine`；引擎失败不扣点（失败 `usedPoints=0`），成功才扣点
- 降级路径：未配置 Key → 规则规划；模型异常且无观察 → 规则降级；已有观察 → 模板汇总；超过最大步数 → FAILED；非法 JSON/未知工具 → 失败步骤回填模型继续
- 规则规划器：关键词意图路由；引号/冒号/“把 X 翻译成”抽取；最后出现语言关键词推断目标语言；`{{tool.field}}` 占位符串联工具
- 可观测：`/actuator/health`=UP、`/actuator/metrics`、`/actuator/prometheus` 200；页面步骤时间线 + 入出参折叠 + 历史任务
- **讲解词**：为了保证课堂演示和离线环境稳定，Agent 内置了规则降级路径；我们本地无 Key 实测 5 类意图全部完成，页面无任何 JS 报错，Actuator 三个端点均 200。

## Slide 11 数据模型与接口设计（11:00–11:50，50s）

- 数据库：25 张基础表 + 4 视图；新增 `agent_tasks`、`agent_steps`（ER 图 `assets/diagrams/agent-er.png`）；`database/04_agent_tables.sql`（并修复既有初始化脚本 `user_id` 类型不一致）
- Agent 接口：`POST /api/agent/tasks`、`GET /api/agent/tasks`、`GET /api/agent/tasks/{id}`、`GET /api/agent/tools`、`GET /api/agent/stream`
- 统一响应：`ApiResponse{success,message,data,error}`；异常映射 400/401/402/409/413/500；`/api/agent/**` 自动受鉴权保护
- 页面 `/agent`：会话输入 + 快捷示例 + 答案卡片 + 步骤时间线 + 历史/工具侧栏
- **讲解词**：数据模型与接口遵循现有工程约定：统一响应包装、统一异常、JWT 鉴权；新增的两张表分别承载任务汇总和步骤轨迹。

## Slide 12 体系结构评估：方法与过程（11:50–13:20，1min30s）

- 方法：场景法 + 轻量 ATAM（业务目标 → 效用树 → 10 个场景 → 敏感点/权衡点/风险/非风险 → 证据 → 改进）
- 质量属性优先级：可用性/可修改性/安全/可测试性/可部署性（高）、可观测性/性能（中高/中）
- 效用树要点（配图/表）：无 Key 可完成、35 测试离线通过、新增工具 1 文件、越权 0 泄露、Compose 一键部署、Actuator 可观测
- 核心结论：本地与云端实测均满足质量目标（无 Key 降级、35 测试、越权 0 泄露、真实 LLM 7 步、ECS 4 容器 healthy 与公网访问、文档翻译端到端已实测）；VMware 复跑与控制台截图仍为待补项（如实说明）
- **讲解词**：评估不是只写结论，我们按 ATAM 的输入—步骤—场景分析完整走了一遍；每个场景都对应到具体架构决策和实际证据，Docker 构建、华为云 ECS 部署与真实 LLM function calling 均已实测，尚未完成的控制台/VM 截图在风险与改进中如实标注。

## Slide 13 关键权衡与风险缓解（13:20–14:10，50s）

- 权衡表（配图/表）：自研 LLM 客户端 vs Spring AI（无新依赖/回归安全 ↔ 自维护协议）；规则降级（离线可用 ↔ 意图覆盖有限）；步骤全量落库（可追踪 ↔ 体积/Token → 截断+步数限制+历史窗口）；单体（快速交付 ↔ 扩展性）；`ddl-auto`（便捷 ↔ 生产风险）
- 风险与缓解：Docker 构建/云端部署与真实 LLM function calling 已验证（ECS 4 容器 healthy、7 步 `fallback=false`）；CORS/Actuator/JWT 默认值生产需加固；SSE 任务重启丢失为已知局限；国内镜像拉取与 HSS SSH 封禁风险已备兜底方案
- **讲解词**：架构没有“全都要”，每个选择都有代价。比如我们自己封装 LLM 客户端换来零新依赖与回归安全，代价是协议维护；步骤落库带来可观测性，我们用截断与步数上限控制成本。

## Slide 14 Docker 容器化封装（14:10–15:40，1min30s）

- **配图**：`assets/diagrams/deployment.png` + `docker compose ps` 截图（已实测：ECS 上 4 容器 healthy，输出见 `07` 6.1；DKR-03 终端截图可在 VM/ECS 补拍）
- 多阶段 `Dockerfile`：`maven:3.9-eclipse-temurin-21` 构建 → `eclipse-temurin:21-jre` 运行；非 root `appuser`；`HEALTHCHECK` 调 `/actuator/health`；默认 `prod` profile
- `docker-compose.yml`：`mysql:8.0`（只读挂载 01~04 SQL，首次自动初始化）+ `redis:7-alpine` + `rustfs/rustfs`（S3 兼容对象存储，替代已下架的 MinIO 官方镜像，应用仍用 MinIO SDK 无改动）+ `app`；健康检查与 `depends_on: service_healthy`；数据卷 5 个
- 配置外置：`.env`（密码/JWT/API Key/端口/APP_BASE_URL/`MAVEN_MIRROR_URL`/`JAVA_OPTS`）；`.dockerignore` 排除大文件与真实数据 dump
- 演示命令：`cp .env.example .env && docker compose up -d --build && docker compose ps`
- 实测：ECS 上 `docker compose build app` 约 407s，镜像 `translation-ai-agent:1.0.0` 709MB；4 容器全部 `healthy`，RustFS 启动日志 `已创建 MinIO 桶: translation-dev`
- **讲解词**：容器化做到一条命令起全套：数据库首次自动执行建表与初始化脚本，应用等三个依赖健康后再启动；镜像里不含任何密钥和测试数据，全部通过 `.env` 注入。对象存储原计划用 MinIO，但官方镜像已下架，我们改用 S3 兼容的 RustFS，应用代码一行没改。

## Slide 15 华为云 ECS 部署（15:40–16:50，1min10s）

- **配图**：公网访问实测截图 `assets/screenshots/ui-agent-cloud.png` + 华为云控制台截图（HW-01/02，待小组登录控制台补）
- 目标架构：单台 ECS（实测 Huawei Cloud EulerOS 3.0，2 vCPU / 3.7 GiB + 2 GiB Swap，EIP）+ 安全组只放行 22/7002 + Docker Compose（Docker 26.1.3 / Compose v2.27.0）；SWR 可选
- 流程：创建 ECS → 安全组 → 安装 Docker/Compose（HCE 用华为云 docker-ce centos/8 源）→ 上传代码（scp 或 git）→ 配置 `.env`（权限 600，真实 Key 不入库）→ `docker compose up -d --build` → `curl /actuator/health` → 公网访问 `/agent`
- 云端实测：4 容器 `healthy`、`/actuator/health`=`{"status":"UP"}`、metrics/prometheus 200；公网 `/agent` 真实大模型 7 步（`deepseek-v4.1-flash-1214`，约 8s，`fallback=false`）；TXT 文档上传→异步翻译（约 4~5s）→下载中文译文，RustFS 读写正常
- 运维与加固：日志/备份（mysqldump、卷备份）/重启/更新；`.env` 权限 600；安全组最小开放；`/actuator` 仅内网；演示后释放资源
- **讲解词**：云端我们选择了作业推荐且成本可控的华为云 ECS 方案，把镜像、编排和配置原样搬到云上；我们在 ECS 上完成了真实构建部署，并验证了公网访问、真实大模型 function calling 与文档翻译完整链路，截图见右；只有控制台实例/安全组页面截图由小组补拍。

## Slide 16 测试与验证证据（16:50–17:50，1min）

- 单元测试：`mvn test` → **35 个测试全部通过**（8 个测试类：3 个既有文档翻译器 + 32 个 Agent 测试：客户端 6、规则规划 8、注册表 3、编排器 7、服务 8）
- 编译：263 个主源码文件编译通过（本机 JDK 17 覆盖 release=17 验证，目标 JDK 21；代码无 21 专属 API）
- 端到端实测：本地 `prod` 启动；无 Key 5 类意图 COMPLETED；真实兼容端点 7 步 `fallback=false`（点数 4 步、语言检测 `fr`、术语新增/检索、润色）；`ui-agent-llm-result.png`
- Docker/云端实测：华为云 ECS `docker compose build app` + `up -d` → 4 容器 healthy、Actuator UP；公网 `/agent` 真实大模型 7 步（`ui-agent-cloud.png`）；文档翻译上传→翻译→下载端到端通过（RustFS）
- 待补项（诚实标注）：VMware 虚拟机内复跑与终端截图、华为云控制台 HW-01/02/05 截图、小组成员信息、15 分钟录屏
- **讲解词**：测试方面，32 个新增 Agent 单测不依赖网络和数据库，覆盖了 LLM 循环、降级、最大步数、非法参数与越权；此外本地和华为云 ECS 都完成了真实大模型与文档翻译的端到端实测，还差的是虚拟机与控制台截图和录屏，我们会在验收前补齐。

## Slide 17 现场演示与备用方案（17:50–19:00，1min10s）

- 现场演示路径：打开 `/agent` → 快捷示例“翻译 + 质量评估” → 展示步骤时间线与入出参 → 语言检测/润色 → 历史任务 → 查看 `/actuator/health`
- 有 Key 时：展示“模型决策：调用工具 [...]”、多步工具调用、最终中文总结；无 Key/断网时：展示“规则降级”徽标与完整步骤（同一页面自动适配）
- 备用素材：`assets/screenshots/ui-agent-llm-result.png`、`ui-agent-cloud.png`、`ui-agent-result.png`、`ui-agent-detect.png`、录屏文件（15 分钟）、Word 文档中的运行记录
- **讲解词**：如果现场网络或 Key 有问题，系统会自动走规则降级，演示流程不中断；我们也提前录了 15 分钟完整操作视频和截图作为备份。

## Slide 18 总结与展望（19:00–20:00，1min）

- 完成情况：Agent 编排 + 7 工具 + 记忆/降级 + 可观测；Docker/华为云部署方案；10 份交付文档 + Word/PPTX；35 个测试通过
- 收获：理解了 Agent 循环、工具协议与 Prompt/上下文工程；学会用 ATAM/场景法做架构权衡与证据化评估
- 后续工作：已在真实兼容端点完成 function calling 实测并在华为云 ECS 完成容器化部署与公网验证；后续补齐 VMware 录屏与控制台截图；生产加固（CORS/Actuator/JWT/迁移工具）；可迁移 Spring AI ChatClient、扩展更多工具
- 结束语：感谢老师与同学，欢迎提问！
- **讲解词**：总结一下，我们交付了一个可运行、可降级、可部署的翻译 Agent 系统，也通过评估识别了真实的风险和演进方向。我们的汇报到这里，谢谢大家，欢迎提问。

---

## 附：时间分配检查

| 部分 | 页码 | 合计时长 |
| --- | --- | --- |
| 开场/背景/团队 | 1–4 | 约 2 分 30 秒 |
| 需求与总体架构 | 5–6 | 约 2 分 45 秒 |
| Agent / 工具 / LLM 封装（重点） | 7–10 | 约 5 分 15 秒 |
| 数据模型/评估/权衡（重点） | 11–13 | 约 3 分 10 秒 |
| Docker/华为云部署（重点） | 14–15 | 约 2 分 40 秒 |
| 测试/演示/总结 | 16–18 | 约 3 分 10 秒 |
| **合计** | 18 页 | **约 19 分 30 秒 + 缓冲 30 秒** |
