# 智能翻译助手（Translation AI Agent）

<p align="center">
  <b>基于 Spring Boot 3 + Spring AI + 通义千问（DashScope）/ 阿里云机器翻译 的多语言智能翻译平台</b>
</p>

<p align="center">
  <img alt="Java" src="https://img.shields.io/badge/Java-21-orange?logo=openjdk&logoColor=white">
  <img alt="Spring Boot" src="https://img.shields.io/badge/Spring%20Boot-3.5.6-6DB33F?logo=springboot&logoColor=white">
  <img alt="Spring AI" src="https://img.shields.io/badge/Spring%20AI-1.0.0--M6-6DB33F">
  <img alt="MySQL" src="https://img.shields.io/badge/MySQL-8.0%2B-4479A1?logo=mysql&logoColor=white">
  <img alt="Redis" src="https://img.shields.io/badge/Redis-6.0%2B-DC382D?logo=redis&logoColor=white">
  <img alt="MinIO" src="https://img.shields.io/badge/MinIO-S3%20Compatible-C72E49?logo=minio&logoColor=white">
  <img alt="License" src="https://img.shields.io/badge/License-MIT-green">
</p>

---

## 项目简介

`translation-ai-agent` 是一个面向多语言场景的智能翻译助手，采用 Spring Boot 3 单体分层架构，内置 Thymeleaf 服务端页面与完整 REST API。

项目将 **机器翻译（阿里云机器翻译 MT）**、**大语言模型（通义千问 Qwen，通过 DashScope OpenAI 兼容接口）**、**检索增强生成（RAG）**、**术语库** 与 **翻译质量评估** 组合为一套可落地的翻译工作流，并配套用户认证、点数计费、会员订阅与订单支付（支付宝 / 微信支付 / 银联，含本地 Mock 降级）等运营能力。

### 核心能力

| 模块 | 说明 |
| --- | --- |
| AI 智能体（Agent） | 新增核心模块：自然语言任务 → 大模型 function calling 规划 → 调用 7 个平台工具（翻译/语言检测/术语检索/新增术语/质量评估/润色/点数查询）→ 观察回填 → 最终答复；支持多轮会话记忆、`agent_tasks`/`agent_steps` 步骤追踪、SSE 流式事件、无 API Key 时的规则降级；页面 `/agent` |
| 文本翻译 | 单条 / 批量翻译，支持语言自动检测、术语约束、RAG 上下文增强与点数扣减（翻译结果缓存接口当前为占位实现） |
| 文档翻译 | 支持 `pdf` / `doc` / `docx` / `xls` / `xlsx` / `ppt` / `pptx` / `txt` 共 8 种格式，异步任务 + 进度查询，尽量保留原文档结构与样式 |
| 对话翻译 | 会话与消息管理、消息同步翻译，支持 SSE 流式推送（`start` / `delta` / `done` / `error`）与 LLM 自动客服回复 |
| 术语库 | 术语条目增删改查（含编辑）、分页/关键字/语言对筛选、CSV/JSON 导入导出（按当前账号隔离）；术语同时参与 RAG 与译后润色；页面 `/terminology` |
| 译后润色 | 基于 OpenAI 兼容大模型（默认 DashScope）对机翻结果进行后编辑（Post-Editing），结合术语库与风格指令，输出术语命中统计 |
| 质量评估 | 从准确性、流畅性、一致性、完整性四个维度打分并给出改进建议（LLM 评估 + 启发式降级） |
| 检索增强（RAG） | 从术语库与历史翻译记录中检索上下文，按需使用 Embedding 做相似度排序，并将术语约束注入 Prompt |
| 用户与鉴权 | 手机号注册/登录（密码或验证码），JWT + Redis 会话，拦截器统一鉴权，`UserContext` 传递当前用户 |
| 点数与会员 | 文本翻译按次扣点、文档翻译按任务扣点，点数不足时使用会员配额；支持包月/包季/包年会员 |
| 订单与支付 | 会员订单创建与查询、扫码预下单、支付确认；支持支付宝、微信支付、银联（占位）及 Mock 收银台降级 |
| 账户与偏好 | 个人资料（真实昵称/邮箱/手机号/角色/会员状态与使用统计，可编辑昵称与邮箱、校验当前密码后修改密码）；系统设置（默认语言对与引擎保存在浏览器本地，自动应用到在线翻译/批量翻译/文档翻译/首页初始选项）；统计分析（真实个人累计数据、语言对与引擎分布、CSV 导出） |
| 可观测性 | 请求日志过滤器、全局异常处理、统一 API 响应包装；Actuator 健康检查与 Prometheus 指标（`/actuator/health`、`/actuator/metrics`、`/actuator/prometheus`）；Agent 任务/步骤表可追踪执行过程 |
| 界面设计 | **Apple 风格设计系统（支持浅色 / 深色主题）**：`#f5f5f7` 浅灰页面 + 纯白大圆角卡片 + 苹果蓝 `#0071e3`；无衬线大字重标题、毛玻璃吸顶导航（右上角月亮/太阳一键切换深浅主题，`localStorage.appleTheme` 持久化）、药丸按钮、分段控件 Tab、浅色/深色两套完整配色；首页含 macOS 风格「AI 智能体」产品窗口；全站统一样式见 `src/main/resources/static/css/proof-desk.css` |
| 容器化部署 | 多阶段 `Dockerfile`（Maven + JDK 21 构建 → JRE 21 非 root 运行）与 `docker-compose.yml`（app + MySQL + Redis + RustFS（S3 兼容对象存储）一键启动，含健康检查与初始化 SQL 挂载）；已在华为云 ECS 实测部署（4 容器 healthy、公网 `/agent` 真实大模型 7 步、文档翻译端到端） |

> 实现蓝图与需求设计见 [`docs/智能翻译助手实现方案.md`](docs/智能翻译助手实现方案.md)。

---

## 技术栈

| 分类 | 技术 |
| --- | --- |
| 语言 / 构建 | Java 21、Maven |
| 后端框架 | Spring Boot 3.5.6（Web、Validation、Thymeleaf、Data JPA、Data Redis、WebSocket、WebFlux/WebClient、Actuator、Micrometer Prometheus） |
| AI 能力 | Spring AI 1.0.0-M6、OpenAI 兼容 Chat Completions（默认 DashScope `qwen3-max`，可用 `DASHSCOPE_BASE_URL`/`DASHSCOPE_MODEL` 切换任意兼容端点，已实测 `deepseek-v4.1-flash-1214`）、WebClient |
| 机器翻译 | 阿里云机器翻译 SDK `alimt20181012` 1.3.1（失败时降级 Mock 引擎） |
| 数据库 | MySQL 8.0+（JPA / Hibernate，`ddl-auto: update`） |
| 缓存 / 会话 | Redis（登录态 `auth:token:{token}`、缓存配置） |
| 对象存储 | MinIO Java SDK 8.5.7（S3 兼容；原始文档与译文存储）。页面下载走后端 `/api/document/download/{id}`、`/download-original/{id}` 流式代理（预签名 URL 指向容器内 `minio:9000`，浏览器不可直连）；Docker Compose 使用 `rustfs/rustfs`，应用代码无需改动 |
| 文档处理 | Apache POI 5.2.4（Word / Excel / PPT）、PDFBox 3.0.2（PDF） |
| 认证 | JJWT 0.11.5（HS256）+ Redis 会话 |
| 消息队列（可选） | RocketMQ Spring Boot Starter 2.3.0（订单 30 分钟延迟取消） |
| 支付 | 支付宝 EasySDK 2.2.3、微信支付 API v3 官方 SDK 0.2.17、银联（占位） |
| 前端 | Thymeleaf 模板 + Bootstrap 5 + jQuery + Font Awesome + ECharts |
| 容器化 / 部署 | Docker 多阶段构建、Docker Compose（MySQL 8 + Redis 7 + RustFS（S3 兼容对象存储）+ App）、华为云 ECS（已实测，SWR 可选） |

---

## 系统架构

```mermaid
flowchart TB
    subgraph Client["浏览器 / 第三方调用方"]
        UI["Thymeleaf 页面<br/>文本翻译 · 文档翻译 · 对话 · 术语库 · 质量评估 · 会员/支付"]
        API["REST API / SSE"]
    end

    subgraph Web["接入层"]
        Filter["RequestLoggingFilter"]
        Auth["AuthTokenInterceptor<br/>JWT + Redis 会话"]
        Advice["ApiResponseAdvice / GlobalExceptionHandler"]
        Controllers["Controller 层<br/>Translation / Document / Chat / Terminology / Quality / Auth / Membership / OrderPayment / Points / Page"]
    end

    subgraph Service["业务服务层"]
        TransSvc["TranslationServiceImpl<br/>缓存 · 扣点 · 引擎路由 · 记录"]
        DocSvc["DocumentTranslationServiceImpl<br/>异步任务 · 进度 · 文档翻译器工厂"]
        ChatSvc["ChatTranslationServiceImpl<br/>会话 · 消息 · 流式推送"]
        TermSvc["TerminologyService 系列<br/>CRUD · 检索 · 统计 · 维护"]
        AiSvc["RagService · PolishServiceImpl · QualityAssessmentServiceImpl<br/>QwenChatService · QwenTranslationService · AliyunTranslationService"]
        BizSvc["AuthServiceImpl · PointsServiceImpl · MembershipServiceImpl<br/>OrderPaymentServiceImpl · PaymentChannelRegistry"]
    end

    subgraph Infra["基础设施与外部服务"]
        MySQL[("MySQL 8<br/>translation")]
        Redis[("Redis<br/>登录态 / 缓存")]
        MinIO[("S3 兼容对象存储<br/>RustFS 容器 / MinIO SDK<br/>原始文档 / 译文")]
        MQ["RocketMQ（可选）<br/>订单延迟取消"]
        DashScope["OpenAI 兼容大模型端点<br/>默认 DashScope · 可配模型"]
        AliyunMT["阿里云机器翻译 MT"]
        Pay["支付宝 / 微信支付 / 银联"]
    end

    UI --> Web
    API --> Web
    Filter --> Auth --> Advice --> Controllers --> Service
    TransSvc --> MySQL
    TransSvc --> Redis
    TransSvc --> AiSvc
    DocSvc --> MinIO
    DocSvc --> MySQL
    ChatSvc --> MySQL
    TermSvc --> MySQL
    AiSvc --> DashScope
    AiSvc --> AliyunMT
    BizSvc --> MySQL
    BizSvc --> Redis
    BizSvc --> MQ
    BizSvc --> Pay
```

更详细的分层说明、核心时序与扩展方式见 [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md)。

---

## 快速开始

> **最快方式（Docker Compose，推荐）**：在装有 Docker（Compose v2）的环境执行
>
> ```bash
> cp .env.example .env      # 修改 MYSQL_ROOT_PASSWORD / MINIO_* / JWT_SECRET，可选填 DASHSCOPE_API_KEY（非 DashScope 端点另设 DASHSCOPE_BASE_URL / DASHSCOPE_MODEL）
> docker compose up -d --build
> # 浏览器访问 http://localhost:7002/ ，AI 智能体页面：http://localhost:7002/agent
> curl http://localhost:7002/actuator/health
> ```
>
> 容器首次启动时 MySQL 自动执行 `database/01~04*.sql` 完成建表初始化；无需本机安装 JDK/Maven/MySQL/Redis/MinIO。完整说明见 `deliverables/06-Docker部署文档.md` 与 `deliverables/07-华为云部署文档.md`。以下为手工本地运行步骤。

### 1. 环境要求

| 组件 | 版本 / 说明 | 是否必需 |
| --- | --- | --- |
| JDK | 21（`pom.xml` 中 `java.version=21`） | 必需 |
| Maven | 3.8+ | 必需 |
| MySQL | 8.0+，字符集 `utf8mb4` | 必需 |
| Redis | 6.0+（本地默认 `localhost:6379`，DB 2） | 必需（登录态依赖 Redis） |
| 对象存储 | S3 兼容存储（Docker Compose 中为 `rustfs/rustfs` 容器；应用使用 MinIO Java SDK 8.5.7 访问，本地默认 `http://localhost:9000`） | 必需（文档翻译依赖对象存储） |
| 大模型 API Key | 任意 OpenAI 兼容 Chat Completions 端点（默认阿里云百炼 / DashScope；非 DashScope 端点另设 `DASHSCOPE_BASE_URL` 与 `DASHSCOPE_MODEL`），用于 Agent 规划与工具调用、LLM 翻译、润色、质量评估、客服回复 | 可选（未配置时 Agent 走规则降级，翻译/质量评估等使用 Mock/启发式；**已在百炼 MaaS `deepseek-v4.1-flash-1214` 实测通过**） |
| Docker + Docker Compose（可选） | 一键部署全套依赖或通过 `docker compose up -d --build` 启动 | 可选（推荐，见上方最快方式） |
| 阿里云机器翻译 AK/SK | 用于 `ALIBABA_CLOUD` 引擎 | 可选（未配置真实密钥时走 Mock 演示） |
| RocketMQ | 用于订单超时自动取消 | 可选（默认关闭监听） |
| 支付宝 / 微信支付 | 沙箱或生产参数 | 可选（未配置时降级本地 Mock 收银台） |

### 2. 初始化数据库

```sql
CREATE DATABASE IF NOT EXISTS `translation`
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;
```

按顺序执行 `database/` 目录下的脚本：

```bash
mysql -u root -p translation < database/01_create_tables.sql   # 建表（22 张核心表）
mysql -u root -p translation < database/02_init_data.sql       # 初始化语言、引擎、术语、系统配置与演示数据
mysql -u root -p translation < database/03_create_indexes.sql  # 索引与视图
mysql -u root -p translation < database/04_agent_tables.sql    # 新增：agent_tasks / agent_steps 两张 Agent 表
```

> 应用配置了 `spring.jpa.hibernate.ddl-auto: update`，启动时会自动补齐实体对应的表结构（例如 `moments` 表与后续新增字段）。表结构说明见 [`docs/DATABASE.md`](docs/DATABASE.md)。

### 3. 配置环境变量

项目**不包含任何真实密钥**，所有敏感配置均可通过环境变量注入。常用变量如下（完整清单见 [`docs/CONFIGURATION.md`](docs/CONFIGURATION.md)）：

| 环境变量 | 默认值 | 说明 |
| --- | --- | --- |
| `DB_URL` | `jdbc:mysql://localhost:3306/translation?...` | MySQL 连接串 |
| `DB_USERNAME` / `DB_PASSWORD` | `root` / `123456` | MySQL 账号密码（本地开发默认值，生产必须修改） |
| `REDIS_HOST` / `REDIS_PORT` / `REDIS_PASSWORD` / `REDIS_DATABASE` | `localhost` / `6379` / 空 / `2` | Redis 连接 |
| `MINIO_ENDPOINT` / `MINIO_ACCESS_KEY` / `MINIO_SECRET_KEY` / `MINIO_BUCKET` | `http://localhost:9000` / `minioadmin` / `minioadmin` / `translation-dev` | MinIO 对象存储 |
| `DASHSCOPE_API_KEY` | 空 | 大模型 API Key（默认对接通义千问 DashScope；任意 OpenAI 兼容端点亦可） |
| `DASHSCOPE_BASE_URL` | `https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions` | OpenAI 兼容 Chat Completions **完整地址**（需含 `/chat/completions`；可指向百炼 MaaS 等兼容端点） |
| `DASHSCOPE_MODEL` | `qwen3-max` | 在线翻译（`QWEN` 引擎）、语言检测、润色、质量评估、客服回复等**普通 LLM 能力**使用的模型（云端实测 `deepseek-v4.1-flash-1017`） |
| `DASHSCOPE_AGENT_MODEL` | 空（复用 `DASHSCOPE_MODEL`） | **AI Agent 编排专用模型**（规划 / 工具决策 / 最终答复；云端实测 `deepseek-v4.1-flash-1214`；留空时与 `DASHSCOPE_MODEL` 相同） |
| `ALIYUN_ACCESS_KEY_ID` / `ALIYUN_ACCESS_KEY_SECRET` | `your-access-key-id` / `your-access-key-secret` | 阿里云机器翻译 AK/SK |
| `JWT_SECRET` | 本地开发默认密钥 | JWT 签名密钥（至少 32 字节，生产必须替换） |
| `ROCKETMQ_NAME_SERVER` | `127.0.0.1:9876` | RocketMQ NameServer 地址 |
| `APP_MQ_ENABLED` | `false` | 是否启用订单取消 MQ 监听 |
| `APP_BASE_URL` | `http://localhost:7002` | 对外访问地址（用于扫码支付回调 / Mock 收银台链接） |
| `PAY_ALIPAY_*` / `PAY_WECHAT_*` | 空 | 支付宝 / 微信支付参数 |

Windows PowerShell 示例：

```powershell
$env:DB_PASSWORD = "your_mysql_password"
$env:DASHSCOPE_API_KEY = "sk-xxxxxxxx"
$env:DASHSCOPE_MODEL = "deepseek-v4.1-flash-1017"        # 在线翻译等普通 LLM 能力
$env:DASHSCOPE_AGENT_MODEL = "deepseek-v4.1-flash-1214"  # AI Agent 编排（可选，留空复用 DASHSCOPE_MODEL）
$env:ALIYUN_ACCESS_KEY_ID = "your-ak"
$env:ALIYUN_ACCESS_KEY_SECRET = "your-sk"
$env:JWT_SECRET = "please-change-me-to-a-random-string-at-least-32-bytes"
```

> 也可以在 `src/main/resources/application-local.yml` 中放置本地配置（该文件已被 `.gitignore` 忽略），启动时加上 `--spring.profiles.active=local`。

### 4. 启动应用

```bash
# 方式一：直接运行
mvn spring-boot:run

# 方式二：打包后运行
mvn clean package -DskipTests
java -jar target/translation-ai-agent-1.0.0.jar
```

启动成功后访问：

- 首页：<http://localhost:7002/>
- 文本翻译：<http://localhost:7002/translate>
- 文档翻译：<http://localhost:7002/document>
- 对话翻译：<http://localhost:7002/chat>
- 术语库：<http://localhost:7002/terminology>
- **AI 智能体：<http://localhost:7002/agent>**（顶部导航“AI 智能体”）
- 会员中心：<http://localhost:7002/membership>
- 健康检查：`GET http://localhost:7002/actuator/health`、`GET http://localhost:7002/api/translation/health`（后者需登录令牌）

首次使用请在右上角“登录”弹窗直接用 **手机号 + 密码** 注册/登录（**默认无需验证码**，密码 6~64 位）；验证码登录/注册仅作为弹窗内可选方式（演示实现，验证码写入后端日志）。云端演示环境已有演示账号：`13900000001 / test123456`（余额充足）。

### 5. 运行测试

```bash
mvn test
```

当前共 **8 个测试类、35 个测试用例**：

- **AI Agent（32 个）**：
  - `service/agent/llm/DashscopeChatClientTest`（6）：请求体、tools/tool_calls 解析、usage、配置判断
  - `service/agent/RuleBasedPlannerTest`（8）：意图路由、文本/语言抽取、占位符计划
  - `service/agent/tool/AgentToolRegistryTest`（3）：注册、OpenAI tools 转换、未知工具
  - `service/agent/AgentOrchestratorTest`（7）：LLM 循环、降级、最大步数、非法参数、未知工具恢复
  - `service/AgentServiceImplTest`（8）：未登录/空消息、任务创建、详情、历史、工具清单、SSE
- **文档翻译器（3 个，既有回归）**：`PptFileTranslatorTest`、`PptxFileTranslatorTest`、`PdfFileTranslatorTest`

---

## 页面与功能入口

| 路由 | 页面 | 说明 |
| --- | --- | --- |
| `/` | 首页 | 平台概览、最近翻译与公告 |
| `/translate` | 文本翻译 | 单条翻译、语言检测、润色、质量评估入口 |
| `/translate/batch` | 批量翻译 | 多段文本批量翻译 |
| `/document` | 文档翻译 | 上传文档、开始翻译、进度轮询、下载译文 |
| `/terminology` | 术语库 | 术语增删改查、搜索/重置、CSV/JSON 导入导出（真实接口） |
| `/chat` | 对话翻译 | 实时聊天翻译（SSE 流式返回）；未登录时展示登录提示并禁用输入 |
| `/agent` | AI 智能体 | 自然语言任务、Agent 步骤时间线、历史任务与工具清单（新增） |
| `/history` | 翻译历史 | 真实翻译历史（筛选 / 详情 / 重新翻译 / 删除 / 清空，按账号隔离） |
| `/quality` | 质量评估 | 重定向到首页真实质量评估标签页（`/#quality-assessment`） |
| `/statistics` | 统计分析 | 当前账号真实统计（翻译次数、文档数、字符数、术语数、质量均分、点数、语言对与引擎分布）与 CSV 导出 |
| `/settings` / `/profile` | 系统设置 / 个人资料 | 默认语言对与引擎偏好（localStorage，应用到翻译页）；真实资料展示与编辑、修改密码 |
| `/membership` / `/membership/pay` / `/membership/success` | 会员与支付 | 套餐、扫码收银台、支付结果 |
| `/orders` / `/orders/{orderNo}` | 订单 | 订单列表与详情 |
| `/moments` | 朋友圈 | 功能未开放说明页（不调用后端、不展示虚构动态） |
| `/login` | 登录 / 注册 | 默认手机号 + 密码（无需验证码）；可选验证码方式 |
| `/help`、`/about`、`/contact` | 帮助 / 关于 / 联系 | 快速上手、点数规则、功能入口、项目介绍与 GitHub 联系方式 |
| `/api-docs`、`/api-keys`、`/feedback` | 开发与反馈 | API 摘要、会话令牌鉴权说明（未开放独立 API Key）、GitHub Issues 反馈模板 |
| `/mock/alipay/precreate`、`/mock/wechat/unifiedorder` | Mock 收银台 | 未配置真实支付参数时的本地降级页 |

---

## API 概览

所有 REST API 以 `/api` 为前缀，除认证、支付与部分会员下单接口外，均需在请求头携带 `Authorization: Bearer <token>`（或 Cookie `auth_token`）。普通 JSON 响应由 `ApiResponseAdvice` 统一包装为：

```json
{ "success": true, "message": null, "data": { }, "error": null }
```

| 模块 | 方法 | 路径 | 说明 |
| --- | --- | --- | --- |
| AI 智能体 | `POST` | `/api/agent/tasks` | 提交并同步执行 Agent 任务（返回最终答复与步骤时间线） |
| AI 智能体 | `GET` | `/api/agent/tasks`、`/api/agent/tasks/{id}` | 当前用户历史任务（分页）/ 任务详情与步骤 |
| AI 智能体 | `GET` | `/api/agent/tools` | 可用工具清单（名称、说明、JSON Schema） |
| AI 智能体 | `GET` | `/api/agent/stream` | SSE 流式执行：`plan` / `tool_call` / `tool_result` / `final` / `error` |
| 认证 | `POST` | `/api/auth/register/phone`、`/api/auth/login/phone` | 手机号 + 密码注册 / 登录 |
| 认证 | `POST` | `/api/auth/code/phone`、`/api/auth/code/register` | 发送登录 / 注册验证码（演示实现，写日志） |
| 认证 | `POST` | `/api/auth/login/phone-code`、`/api/auth/register/phone-code` | 手机号 + 验证码登录 / 注册 |
| 认证 | `POST` | `/api/auth/logout` | 退出登录（删除 Redis 会话并清除 Cookie） |
| 文本翻译 | `POST` | `/api/translation/translate` | 文本翻译（引擎 `ALIBABA_CLOUD` / `QWEN`） |
| 文本翻译 | `POST` | `/api/translation/batch-translate` | 批量翻译 |
| 文本翻译 | `POST` | `/api/translation/detect-language` | 语言检测 |
| 文本翻译 | `GET` | `/api/translation/supported-languages` | 支持的语言列表 |
| 文本翻译 | `GET` | `/api/translation/engines` | 可用引擎列表 |
| 文本翻译 | `GET` | `/api/translation/check-language-pair` | 检查语言对是否支持 |
| 文本翻译 | `POST` | `/api/translation/polish` | 术语 / 风格约束下的译后润色 |
| 文本翻译 | `GET` | `/api/translation/history` | 当前登录用户的翻译历史分页（关键词 / 语言对 / 引擎 / 最近 N 天筛选） |
| 文本翻译 | `GET` / `DELETE` | `/api/translation/history/{id}` | 查看 / 删除单条翻译记录（仅限本人） |
| 文本翻译 | `DELETE` | `/api/translation/history` | 清空当前用户的全部翻译历史 |
| 文本翻译 | `POST` | `/api/translation/history/{id}/retranslate` | 重新翻译历史记录（默认沿用原引擎，否则 QWEN） |
| 文本翻译 | `GET` | `/api/translation/health` | 服务健康检查 |
| 文档翻译 | `POST` | `/api/document/upload` | 上传文档并创建待翻译任务（multipart） |
| 文档翻译 | `POST` | `/api/document/start/{id}` | 扣点并启动（或重启）翻译任务 |
| 文档翻译 | `GET` | `/api/document/list` | 当前用户文档任务分页列表 |
| 文档翻译 | `GET` | `/api/document/progress/{id}` | 查询任务进度 |
| 文档翻译 | `GET` | `/api/document/download/{id}` | 下载译文（二进制流，附件文件名 `translated_<原名>`） |
| 文档翻译 | `GET` | `/api/document/download-original/{id}` | 下载原始上传文档（二进制流，附件文件名 `<原名>`；前端“下载原件/导出”使用） |
| 文档翻译 | `GET` | `/api/document/download-url/{id}`、`/original-url/{id}` | 预签名下载链接（10 分钟有效；地址为应用配置的对象存储端点，容器部署下为内网 `minio:9000`，浏览器应改用上面的后端代理接口） |
| 文档翻译 | `DELETE` | `/api/document/delete/{id}` | 删除任务 |
| 对话翻译 | `POST` / `GET` / `PUT` | `/api/chat/sessions`、`/api/chat/sessions/{sessionId}` | 创建 / 查询 / 更新会话 |
| 对话翻译 | `POST` | `/api/chat/sessions/{sessionId}/end` | 结束会话 |
| 对话翻译 | `POST` / `GET` | `/api/chat/messages`、`/api/chat/sessions/{sessionId}/messages` | 发送消息（同步返回译文）/ 消息列表 |
| 对话翻译 | `GET` | `/api/chat/sessions/{sessionId}/stream`、`/events`、`/auto-reply` | SSE 流式翻译、事件订阅、LLM 自动客服回复 |
| 术语库 | `GET` / `POST` / `PUT` / `DELETE` | `/api/terminology`、`/api/terminology/{id}`、`/api/terminology/stats` | 术语 CRUD 与统计 |
| 质量评估 | `POST` | `/api/quality/assess` | 译文质量四维评估 |
| 点数 | `GET` | `/api/points/balance` | 当前用户点数余额 |
| 用户 | `GET` / `PUT` | `/api/user/profile` | 获取 / 更新当前用户真实资料（昵称、邮箱、手机号、角色、会员状态、注册与最后登录时间） |
| 用户 | `PUT` | `/api/user/password` | 修改密码（校验当前密码，新密码 6~64 位） |
| 统计 | `GET` | `/api/statistics/overview` | 当前用户真实统计：翻译次数、文档数、字符数、术语数、质量均分、点数、语言对与引擎分布 |
| 会员 | `GET` / `POST` | `/api/membership/plans`、`/api/membership/subscribe` | 会员套餐（公开定价）/ 直接开通 |
| 订单 | `POST` / `GET` | `/api/membership/order`、`/api/membership/order/{orderNo}`、`/api/membership/orders` | 创建订单 / 订单详情 / 我的订单 |
| 支付 | `POST` | `/api/payment/prepay`、`/api/payment/pay`、`/api/payment/confirm` | 扫码预下单 / 直接支付（模拟）/ 确认支付（模拟） |

完整的请求参数、响应字段与示例见 [`docs/API.md`](docs/API.md)。

---

## 项目结构

```text
translation-ai-agent/
├── pom.xml                                  # Maven 构建配置（Java 21 / Spring Boot 3.5.6 / Actuator）
├── README.md
├── LICENSE
├── Dockerfile                               # 多阶段镜像构建（新增）
├── docker-compose.yml                       # 一键编排：mysql + redis + minio + app（新增）
├── .dockerignore / .env.example             # 构建排除与配置模板（新增）
├── docs/
│   ├── 智能翻译助手实现方案.md              # 需求与实现蓝图
│   ├── ARCHITECTURE.md                      # 架构设计说明
│   ├── API.md                               # REST / SSE 接口文档
│   ├── CONFIGURATION.md                     # 配置项与环境变量清单
│   ├── DEPLOYMENT.md                        # 部署与运维指南
│   ├── DATABASE.md                          # 数据库设计说明
│   └── reppit/assignment-agent-upgrade/     # 本次课程改造过程文档（research/proposal/plan）
├── deliverables/                            # 课程作业交付物（需求/设计/评估/部署文档 + Word/PPTX + 图表/截图）
├── scripts/                                 # 交付文档生成脚本（图表 / Word / PPTX）
├── database/
│   ├── 01_create_tables.sql                 # 建表脚本（22 张核心表）
│   ├── 02_init_data.sql                     # 初始化数据
│   ├── 03_create_indexes.sql                # 索引与视图
│   ├── 04_agent_tables.sql                  # 新增：agent_tasks / agent_steps 两表
│   └── PROJECT_SUMMARY.md                   # 数据库设计总结
└── src/
    ├── main/
    │   ├── java/cn/net/hbl/ai/translation/
    │   │   ├── TranslationAiAgentApplication.java
    │   │   ├── config/          # Web / Redis / MinIO / 异步线程池 / DashScope / 支付 / Agent 配置
    │   │   ├── controller/      # REST 与页面控制器（12 个，含 AgentController）
    │   │   ├── converter/       # 枚举转换器
    │   │   ├── dto/             # 请求 / 响应 DTO（含 auth、chat、agent 子包；68 个）
    │   │   ├── entity/          # JPA 实体（24 个，含 AgentTask / AgentStep）
    │   │   ├── enums/           # 业务枚举（22 个，含 3 个 Agent 枚举）
    │   │   ├── exception/       # 自定义异常
    │   │   ├── filter/          # 请求日志过滤器
    │   │   ├── handler/         # 全局异常处理
    │   │   ├── mq/              # RocketMQ 订单延迟取消（生产者 / 监听器）
    │   │   ├── payment/         # 支付渠道抽象与支付宝 / 微信 / 银联实现
    │   │   ├── repository/      # Spring Data JPA 仓库（16 个，含 AgentTask/AgentStep 仓库）
    │   │   ├── security/        # JWT、鉴权拦截器、用户上下文
    │   │   ├── service/         # 业务服务接口与实现
    │   │   │   ├── agent/       # 新增：Agent 编排 / 规则规划 / 事件 / LLM 客户端 / 工具协议与 7 个工具
    │   │   │   ├── file/        # 文档翻译器（PDF / Word / Excel / PPT / TXT）
    │   │   │   ├── impl/        # 核心业务实现（含 AgentServiceImpl）
    │   │   │   ├── llm/         # RAG 检索与通义千问对话
    │   │   │   ├── sse/         # SSE 流式推送
    │   │   │   └── translation/ # 翻译引擎适配（阿里云 MT / Qwen）
    │   │   └── util/            # 密码工具、用户上下文工具
    │   └── resources/
    │       ├── application.yml  # 应用配置（敏感项全部支持环境变量覆盖；含 app.agent.*）
    │       ├── application-prod.yml  # 生产/容器 profile（关闭 SQL 调试日志、INFO 级别、模板缓存）
    │       ├── static/          # 静态资源
    │       └── templates/       # Thymeleaf 模板（27 个文件：26 个页面 + layout/base.html，含 agent.html）
    └── test/java/...            # 8 个测试类 / 35 个测试用例（Agent 32 个 + 文档翻译器 3 个）
```

---

## 核心设计要点

- **AI Agent 编排（新增）**：`AgentOrchestrator` 实现“规划 → 工具调用 → 观察 → 收敛”循环（最多 `app.agent.max-steps=6` 步）：`DashscopeChatClient` 通过 OpenAI 兼容接口进行 function calling；`AgentToolRegistry` 自动收集 7 个工具；每步写入 `agent_steps`，任务汇总写入 `agent_tasks`；同 `sessionId` 最近 10 条完成任务作为多轮记忆；无 `DASHSCOPE_API_KEY` 或模型异常且无观察结果时自动切换 `RuleBasedPlanner` 规则降级（`{{tool.field}}` 占位符串联工具），保证离线可演示；同步接口 `POST /api/agent/tasks` 与 SSE 接口 `GET /api/agent/stream` 共用同一编排与步骤结构。
- **容器化部署（新增）**：`Dockerfile` 多阶段构建（Maven + JDK 21 → JRE 21，非 root，`HEALTHCHECK /actuator/health`，默认 `prod` profile，可选构建参数 `MAVEN_MIRROR_URL`）；`docker-compose.yml` 编排 `app + mysql:8.0 + redis:7-alpine + minio`（`minio` 服务使用 S3 兼容的 `rustfs/rustfs:latest`，因 MinIO 官方 Docker Hub 镜像已下架；应用仍走 MinIO SDK），首次启动只读挂载 `database/01~04*.sql` 自动初始化（不挂载真实数据导出），健康检查 + `depends_on: service_healthy`；全部配置由 `.env` 注入；已在华为云 ECS 实测 `docker compose up -d --build` 4 容器 healthy（见 `deliverables/07-华为云部署文档.md` 6.1）。
- **多引擎路由与降级**：`TranslationServiceImpl` 默认使用 `ALIBABA_CLOUD`，可选 `QWEN`；其他引擎名走 Mock 演示引擎。语言检测按 `Qwen → 阿里云 → Mock` 逐级降级，保证外部服务不可用时主流程不中断。
- **RAG 上下文**：`RagService` 从术语库与历史翻译记录中检索上下文，若容器中存在 `EmbeddingModel` 则做余弦相似度排序，否则使用关键词检索；术语以 `[[...]]` 形式预处理进源文本，并作为约束写入 Prompt。
- **文档翻译保真**：`DocumentTranslationServiceImpl` 通过 `DocumentFileTranslatorFactory` 按扩展名选择翻译器，基于 POI / PDFBox 在保留段落、表格、文本框与样式的前提下替换文本；使用任务版本号保证重复点击“开始翻译”时安全重启旧线程。
- **统一响应与异常**：`ApiResponseAdvice` 统一包装 `/api/**` 的 JSON 响应（SSE 与二进制下载除外），`GlobalExceptionHandler` 统一转换为 `ApiResponse` 错误体。
- **安全配置**：仓库内不保存任何真实密钥；数据库、Redis、MinIO、AI 服务与支付参数全部通过环境变量覆盖；`JwtUtil` 支持 `JWT_SECRET` 注入。

---

## 已知限制与后续规划

- 登录/注册弹窗默认使用“手机号 + 密码”（无需验证码，适合系统/演示账号直接登录）；验证码登录/注册为可选方式，目前为演示实现：生成后仅输出到日志，未接入短信服务商；验证码存储为单机内存 `ConcurrentHashMap`。
- 未配置真实密钥时，翻译、支付等能力会进入 Mock / 本地降级流程，仅用于演示，不可用于生产。
- 银联渠道为占位实现（返回 `unionpay://qr?...` 自定义 scheme），完整接入需对接银联预下单接口。
- 支付确认接口 `/api/payment/confirm` 目前为模拟回调，不校验第三方签名；生产环境需接入支付宝 / 微信官方异步通知验签。
- `/translate`、`/translate/batch`、`/document` 及首页文档上传的翻译引擎下拉已统一为 `QWEN`（大模型翻译）与 `ALIBABA_CLOUD`（阿里云机器翻译，需配置 `ALIYUN_ACCESS_KEY_ID/SECRET`）；未配置阿里云 AK/SK 时选 `ALIBABA_CLOUD` 会明确提示翻译失败且不扣点。
- `api-keys`、`help`、`api-docs`、`feedback`、`about`、`contact` 页面已提供（Apple 风格静态说明页，复用统一布局）；`/moments` 为「暂未开放」说明页；`/quality` 重定向到首页真实质量评估标签页；当前未开放独立 API Key 管理，接口采用登录会话令牌。
- `spring.jpa.show-sql` 与 SQL 参数日志默认开启，生产部署前请按 [`docs/DEPLOYMENT.md`](docs/DEPLOYMENT.md) 收敛。
- 翻译结果缓存方法 `getTranslationCache` / `setTranslationCache` 当前为空实现；`detectLanguage` 与 `getSupportedLanguages` 使用 Spring Cache 注解缓存。
- **AI Agent 相关限制**：未配置 `DASHSCOPE_API_KEY` 时仅能走规则降级路径（支持翻译+质量评估、润色、语言检测、术语检索、点数查询；`add_terminology` 等复杂参数抽取依赖大模型路径）；规则路径翻译在无任何引擎密钥时使用 `MOCK` 演示引擎；质量评估兜底为本地启发式评分；`/actuator/**` 默认未纳入登录鉴权，生产需通过安全组/Nginx 限制访问（详见 `docs/DEPLOYMENT.md` 与 `deliverables/04-软件体系结构分析与评估.md`）。
- **大模型兼容性与双模型路由**：`ai.dashscope.base-url` 可指向任意 OpenAI 兼容 Chat Completions 端点（完整 `/chat/completions` 地址），目标模型需支持 tools/tool_calling。云端实测：普通在线翻译等使用 `DASHSCOPE_MODEL=deepseek-v4.1-flash-1017`（日志 `QWEN 翻译成功，model=deepseek-v4.1-flash-1017`），Agent 编排使用 `DASHSCOPE_AGENT_MODEL=deepseek-v4.1-flash-1214`（任务 `model=deepseek-v4.1-flash-1214`、`fallback=false`、7 步：模型规划→翻译→评估→最终答复）。
- **在线翻译计费/页面修复**：引擎返回 `status=ERROR` 时不再扣点（返回 `usedPoints=0`、余额不变）；`/translate`、`/translate/batch` 已修复请求字段为 `translationEngine` 并对接真实翻译接口（批量页不再是前端模拟），`/translate/batch` 模板布局修复为 200 可访问；`TranslationController` 以服务端登录态为准覆盖 `userId`，防止客户端伪造用户 ID 扣他人点数。
- **文档翻译导出修复**：原先首页“文档翻译”结果里的“下载/下载原件”打开的是 `http://minio:9000/...` 预签名链接（容器内网地址，浏览器不可达）。现改为统一由后端流式代理下载：新增 `GET /api/document/download-original/{id}`（下载原件），`GET /api/document/download/{id}` 使用 ASCII 回退名 + UTF-8 `filename*`（支持中文文件名）；首页与 `/document` 页面的下载改用带 `Authorization` 的 `fetch` + Blob 保存（均支持下载译文与原件）；`/document` 页轮询刷新在任务数据未变化或下拉菜单展开时不再重绘 DOM，避免“下载/删除”菜单被轮询关闭。
- **交付物说明**：`deliverables/` 包含课程全套文档（Markdown + 生成 Word）、PPTX、图表与 **Apple 风格新界面实测截图**（`ui-home.png` 首页浅色、`ui-home-dark.png` 首页深色、`ui-agent-initial.png`、`ui-agent-llm-result.png`、`ui-agent-result.png`、`ui-agent-detect.png`、`ui-agent-cloud.png`）；华为云 ECS 已完成实际构建、4 容器运行、公网访问与文档翻译端到端验证（见 `deliverables/07-华为云部署文档.md` 6.1），控制台类截图（HW-01/02/05）与 VMware 录屏由小组补充。
- **翻译历史真实化**：`/history` 页已接入 `GET /api/translation/history`（JPA Specification 按登录用户 + 关键词 + 语言对 + 引擎 + 最近天数筛选），支持查看详情、重新翻译（默认沿用 QWEN / ALIBABA_CLOUD）、删除、清空本人历史；记录归属由服务端强制校验（非本人返回 400），未登录 401。
- **全站前端巡检与修复（2026-12-25 补充）**：修复 `document`/`moments` 的 `window.showToast` 误判（此前所有文档提示退化为 `alert`）与 `history`/`batch-translate`/首页下载失败提示的同类问题；`/translate` 重复 `loadingOverlay` id；`/document` 图标按钮补充 `aria-label`；未登录访问 `/document`、`/history`、`/terminology`、`/statistics`、`/profile`、`/chat` 不再发出 401 请求；修复 `base.html` 全局表单提交处理器导致 JS 接管表单（历史搜索、个人资料）按钮被永久禁用的问题；首页空输入校验/提示统一为 Apple Toast 并修复「自动检测」参与语言交换后源目标语言相同的问题；术语库实现编辑、CSV/JSON 导入导出并移除静态假数据；个人资料/统计接入真实 `/api/user/profile`、`/api/user/password`、`/api/statistics/overview`；系统设置改为本地偏好并应用到翻译/批量/文档/首页；`/membership/plans` 允许未登录读取用于会员页定价；新增帮助/关于/联系/API 文档/鉴权说明/反馈 6 个页面，404/500 路由清零。
- **前端第二轮加固（2026-12-26）**：`layout/base.html` 的 `Utils` 新增 `escapeHtml` / `parseLocalDateTime` / `formatDateTime` / `extractErrorMessage` / `clearAuthState` / `streamSse`（基于 `authorizedFetch` 携带 Bearer 的 SSE 读取）；`showToast` 改为 DOM API + `textContent` 防 XSS；`/chat` 与首页客服对话统一使用 `Utils.streamSse`；`/agent` 历史任务增加分页（上一页/下一页）与请求竞态保护；文档/历史/术语/批量/翻译/会员/订单/支付/个人资料/统计等页面统一 `authorizedFetch`、错误信息提取、动态内容转义、Safari 兼容日期格式与未登录/401 状态清理；会员订单价格统一为 49/139/299 元（`OrderPaymentServiceImpl` 对齐前端与套餐接口）；支付 Mock 收银台链接支持 `app.base-url` 回退 `app.baseUrl`（默认 `http://localhost:7002`）；首页/设置/关于页展示当前运行模型名；`/api-keys` 页面标题改为「API 调用说明」；移除未使用的 `templates/fragments/sidebar.html` 与 `templates/quality.html`；`proof-desk.css` 补充深色主题与表单控件样式；`mvn -B -Djava.version=17 test` 35/35 通过。

---

## 文档索引

| 文档 | 内容 |
| --- | --- |
| [`docs/智能翻译助手实现方案.md`](docs/智能翻译助手实现方案.md) | 需求范围、总体架构、各功能模块实现方案与 AI 增强规划 |
| [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) | 分层架构、核心业务流程、鉴权机制、降级策略与扩展点 |
| [`docs/API.md`](docs/API.md) | 全部 REST / SSE 接口、请求响应字段、枚举值与调用示例 |
| [`docs/CONFIGURATION.md`](docs/CONFIGURATION.md) | `application.yml` 配置项说明、环境变量清单与本地开发配置建议 |
| [`docs/DEPLOYMENT.md`](docs/DEPLOYMENT.md) | 本地启动、生产部署清单、Nginx 反向代理、监控与故障排查 |
| [`docs/DATABASE.md`](docs/DATABASE.md) | 数据库表结构、实体映射与数据关系说明 |
| [`database/PROJECT_SUMMARY.md`](database/PROJECT_SUMMARY.md) | 数据库设计项目总结 |
| [`deliverables/README.md`](deliverables/README.md) | **课程作业交付物索引**：需求文档 / 架构设计 / 功能设计 / 体系结构评估 / 源码结构 / Docker 部署 / 华为云部署 / PPT / 录屏脚本 / 分工表（含 Word 与 PPTX 生成物） |

---

## 安全说明

1. 仓库中已移除真实服务器地址、密码与对象存储密钥，请勿在提交中写入任何真实凭据。
2. 生产环境必须设置：`DB_PASSWORD`、`REDIS_PASSWORD`、`MINIO_ACCESS_KEY`、`MINIO_SECRET_KEY`、`JWT_SECRET`、`DASHSCOPE_API_KEY`、`ALIYUN_ACCESS_KEY_ID`、`ALIYUN_ACCESS_KEY_SECRET` 以及支付相关参数。
3. `database/translation_init_2025-12-01.sql` 为包含真实用户数据的本地数据导出，已通过 `.gitignore` 排除，不随仓库发布。
4. 如发现安全问题，请通过 GitHub Issues 或仓库主页联系方式私下告知，不要直接公开敏感信息。

---

## 许可证

本项目基于 [MIT License](LICENSE) 开源。

## 作者

- GitHub：[@LongLongMorty](https://github.com/LongLongMorty)
- 邮箱：2134693323@qq.com
