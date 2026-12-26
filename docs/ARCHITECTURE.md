# 架构设计说明

本文档描述 `translation-ai-agent` 的整体架构、核心业务流程、鉴权机制、降级策略与扩展方式。

- 基础包名：`cn.net.hbl.ai.translation`
- 端口：`7002`（`server.port`）
- 技术基线：Spring Boot 3.5.6、Java 21、Spring AI 1.0.0-M6

---

## 1. 总体架构

系统为单体分层架构，包含 6 个逻辑层：

| 层次 | 位置 | 职责 |
| --- | --- | --- |
| 接入层 | `filter/`、`config/WebConfig`、`config/WebMvcConfig`、`security/AuthTokenInterceptor`、`config/ApiResponseAdvice`、`handler/GlobalExceptionHandler` | 请求日志、CORS、统一响应包装、鉴权拦截、异常转换 |
| 控制层 | `controller/` | REST API 与页面路由；参数绑定与校验，业务逻辑委托给服务层 |
| 业务服务层 | `service/`、`service/impl/` | 翻译、文档翻译、对话翻译、术语库、质量评估、润色、认证、点数、会员、订单支付 |
| 领域能力层 | `service/translation/`、`service/llm/`、`service/file/`、`service/sse/`、`payment/`、`mq/` | 翻译引擎适配、RAG、文档翻译器、SSE 推送、支付渠道、延迟取消消息 |
| 数据访问层 | `repository/`、`entity/`、`dto/`、`enums/`、`converter/` | Spring Data JPA 仓库、实体、请求/响应模型、枚举与转换器 |
| 基础设施 | MySQL、Redis、S3 兼容对象存储（应用用 MinIO Java SDK；Docker Compose 中为 RustFS）、RocketMQ（可选）、OpenAI 兼容大模型端点（默认 DashScope）、阿里云 MT、支付宝 / 微信支付 | 持久化、会话、对象存储、消息、AI 与支付外部依赖 |

```mermaid
flowchart LR
    subgraph 接入层
        A[RequestLoggingFilter] --> B[AuthTokenInterceptor]
        B --> C[Controller]
        C --> D[ApiResponseAdvice]
        C -.异常.-> E[GlobalExceptionHandler]
    end
    subgraph 业务层
        C --> F[TranslationService]
        C --> G[DocumentTranslationService]
        C --> H[ChatTranslationService]
        C --> I[TerminologyService]
        C --> J[QualityAssessmentService / PolishService]
        C --> K[AuthService / PointsService / MembershipService / OrderPaymentService]
    end
    subgraph 能力层
        F --> L[RagService]
        F --> M[AliyunTranslationService]
        F --> N[QwenTranslationService]
        G --> O[DocumentFileTranslator 工厂]
        H --> P[QwenChatService / SSE]
        J --> Q[OpenAI 兼容 Chat Completions<br/>默认 DashScope / 可由环境变量指定兼容端点与模型]
        K --> R[PaymentChannelRegistry]
        K --> S[RocketMQ OrderCancelProducer]
    end
    subgraph 数据层
        F --> T[(translation_records / quality_assessments)]
        G --> U[(document_translations / file_storage)]
        H --> V[(chat_sessions / chat_messages)]
        I --> W[(terminology_entries / categories)]
        K --> X[(users / points / membership_orders / payment_records)]
        G --> Y[(MinIO)]
        B --> Z[(Redis auth:token:*)]
    end
```

### 请求处理管线

1. `RequestLoggingFilter`（`OncePerRequestFilter`）记录请求日志。
2. `WebConfig` 配置 `/api/**` 的 CORS（`allowedOriginPatterns("*")`、允许凭证、方法 GET/POST/PUT/DELETE/OPTIONS）与静态资源映射。
3. `WebMvcConfig` 注册两个拦截器（均作用于 `/api/**`）：
   - `ApiResponseInterceptor`：记录 `/api/**` 请求开始与完成的调试日志；
   - `AuthTokenInterceptor`：校验登录态并绑定 `UserContext`。放行 `/api/auth/**`、`/api/payment/**`、`/api/membership/order`、`/api/membership/order/**` 及静态资源。
4. Controller 处理请求；JSON 响应经 `ApiResponseAdvice` 包装为 `ApiResponse`（`SseEmitter`、`text/event-stream`、`byte[]` 不包装）。
5. 异常由 `GlobalExceptionHandler`（仅 `@RestController`）统一转换为 `ApiResponse` 错误体，并映射 HTTP 状态码（400 / 401 / 403 / 404 / 413 / 500 等）。

---

## 2. 鉴权与用户上下文

- **注册 / 登录**：`AuthServiceImpl` 使用 `PasswordUtils`（随机盐 + 哈希）存储密码，支持手机号 + 密码、手机号 + 验证码两种方式；前端登录/注册弹窗**默认使用手机号 + 密码（无需验证码，系统/演示账号可直接登录）**，验证码作为可选切换方式。验证码由 `VerificationCodeServiceImpl` 生成，6 位数字、5 分钟有效、60 秒发送冷却，当前为内存存储且仅打印日志（演示实现）。
- **令牌签发**：登录成功后 `JwtUtil.generateToken` 签发 HS256 JWT（有效期 7 天，claims 含 `userId`、`username`），同时写入 Redis：
  - Key：`auth:token:{token}`
  - Value：用户 JSON
  - TTL：7 天
- **令牌校验**：`AuthTokenInterceptor` 依次从 `Authorization: Bearer <token>` 或 Cookie `auth_token` 提取令牌，校验 JWT 签名与过期时间，并确认 Redis 会话仍存在；校验通过后将用户写入 `UserContext`（`ThreadLocal`），请求结束在 `afterCompletion` 中清理。
- **登出**：`POST /api/auth/logout` 删除 Redis 会话并清除 `auth_token` Cookie。
- **JWT 密钥**：`JwtUtil` 优先读取环境变量 `JWT_SECRET`，其次 JVM 参数 `-Djwt.secret`，未配置时回退到本地开发默认密钥（长度需 ≥ 32 字节）。

```mermaid
sequenceDiagram
    participant C as 客户端
    participant A as AuthController
    participant S as AuthServiceImpl
    participant R as Redis
    participant I as AuthTokenInterceptor
    participant API as 业务 API
    C->>A: POST /api/auth/login/phone {phone, password}
    A->>S: loginByPhone()
    S->>S: 校验密码 (PasswordUtils)
    S->>S: JwtUtil.generateToken (7 天)
    S->>R: SET auth:token:{token} = user JSON (TTL 7 天)
    S-->>C: {user, token, expiresIn}
    C->>I: GET /api/points/balance (Authorization: Bearer token)
    I->>I: 解析并校验 JWT
    I->>R: GET auth:token:{token}
    R-->>I: user JSON
    I->>I: UserContext.set(user)
    I->>API: 放行
    API-->>C: ApiResponse{success, data}
```

---

## 3. 文本翻译流程

核心实现：`TranslationServiceImpl#translate`。

```mermaid
flowchart TD
    A[POST /api/translation/translate] --> B[参数校验 isValid / 语言对支持检查]
    B --> C{缓存命中?}
    C -- 是 --> D[返回缓存结果, 不扣点]
    C -- 否 --> E[计算所需点数<br/>app.points.text-deduction 默认 1]
    E --> F{存在 userId?}
    F -- 是 --> G[扣点: 先点数余额, 不足再扣会员配额<br/>均不足抛 InsufficientPointsException]
    F -- 否 --> H
    G --> H{useRag 或 useTerminology?}
    H -- 是 --> I[RagService.buildRagContext<br/>术语映射 / 历史片段 / 关键词 / Embedding 排序 / 预处理源文本]
    H -- 否 --> J
    I --> J{translationEngine}
    J -- ALIBABA_CLOUD --> K[AliyunTranslationService.translate]
    J -- QWEN --> L[QwenTranslationService.translate]
    J -- 其他 --> M[performMockTranslation 演示引擎]
    K --> N[成功则写缓存 setTranslationCache]
    L --> N
    M --> N
    N --> O[注入 usedPoints / pointsBalance]
    O --> P[保存 translation_records]
    P --> Q[返回 TranslationResponse]
    G -. 异常 .-> R[捕获异常, 返回 status=ERROR 的 TranslationResponse]
```

补充说明：

- **支持语言**：`zh`、`en`、`ja`、`ko`、`fr`、`de`、`es`、`ru`、`ar`、`pt`（`TranslationServiceImpl.SUPPORTED_LANGUAGES`）。
- **可用引擎列表**：`/api/translation/engines` 返回 `ALIBABA_CLOUD`、`QWEN`、`TENCENT`、`GOOGLE`、`MICROSOFT`、`DEEPL`；其中真正接入外部服务的是 `ALIBABA_CLOUD` 与 `QWEN`，其余名称会落入 Mock 演示逻辑。
- **缓存现状**：`getTranslationCache` 当前固定返回 `null`、`setTranslationCache` 仅记录日志（占位实现），因此文本翻译实际每次都会调用引擎并扣点；`detectLanguage`、`getSupportedLanguages` 使用 Spring Cache 注解（`@Cacheable`）缓存。
- **语言检测降级链**：`QwenTranslationService.detectLanguage` → `AliyunTranslationService.detectLanguage` → `performMockLanguageDetection`。
- **点数扣减**：`TranslationServiceImpl.performDeduction` 优先扣点数余额（`pointsService.deduct`），不足部分扣会员配额（`membershipService.consumeQuota`），均不足抛 `InsufficientPointsException`；由于异常在方法内部被捕获，接口仍返回 HTTP 200，但 `data.status = "ERROR"` 且 `data.errorMessage` 为失败原因（如点数不足）。
- **翻译记录**：翻译成功时写入 `translation_records`（含源/目标语言、引擎、字符数、耗时、点数、状态等，用户 ID 可为空表示匿名）。

---

## 4. RAG 检索增强

核心实现：`service/llm/RagService`。当 `useRag=true`（默认）或 `useTerminology=true`（默认）时，在调用翻译引擎之前构建 `RagContext`：

1. **关键词提取**：对源文本做归一化、按空白切分、去重并过滤长度 < 2 的词，最多 50 个。
2. **术语映射（glossaryMap）**：根据语言对、领域、用户与源文本匹配术语库，生成 `源术语 → 目标术语` 映射。
3. **历史检索（historySnippets）**：优先按用户维度检索历史翻译记录，最多 `topK`（默认 5）条，作为翻译记忆示例。
4. **上下文片段（contextSnippets）**：拼接“术语约束”与“翻译记忆示例”；若 Spring 容器中存在 `EmbeddingModel` Bean，则对片段做嵌入与余弦相似度排序后取 TopK，否则保留关键词检索结果。
5. **源文本预处理（preprocessedSourceText）**：将命中的术语以 `[[目标术语]]` 形式注入源文本；Prompt 要求模型保持 `[[...]]` 内容不变并在最终输出中去除括号。
6. 构建结果以 `ragContext` 放入 `TranslationRequest`，供 `QwenTranslationService` 的 Prompt 使用。

```mermaid
flowchart LR
    S[源文本 + 语言对 + domain + userId] --> K[关键词提取]
    S --> G[术语库检索]
    S --> H[历史翻译记录检索]
    G --> C[上下文片段 contextSnippets]
    H --> C
    C --> E{EmbeddingModel 可用?}
    E -- 是 --> R[Embedding 余弦相似度 TopK 排序]
    E -- 否 --> T[保留关键词检索结果]
    G --> P[源文本术语预处理 [[...]]]
    R --> O[RagContext]
    T --> O
    P --> O
    K --> O
```

> 说明：`TranslationServiceImpl` 中仅构建并注入了 `RagContext`，`AliyunTranslationService` 未直接读取 `ragContext`；RAG Prompt 注入主要作用于 `QWEN` 引擎。

---

## 5. 文档翻译流程

核心实现：`DocumentTranslationServiceImpl` + `service/file/*`。

### 5.1 阶段一：上传

接口 `POST /api/document/upload`（multipart）：

1. 校验扩展名是否受支持：`pdf`、`doc`、`docx`、`xls`、`xlsx`、`ppt`、`pptx`、`txt`。
2. 生成对象名 `original/{uuid}-{原始文件名}`，上传原文件到 MinIO（`StorageService`）。
3. 从 `UserContext` 获取当前用户 ID，创建 `document_translations` 任务记录：状态 `PENDING`、进度 0、`translationType`、`translationEngine`、`useTerminology`、`priority` 等；同时写入 `file_storage` 元数据。
4. 此阶段**不扣点**，返回任务实体。

### 5.2 阶段二：启动与异步翻译

接口 `POST /api/document/start/{id}`：

```mermaid
sequenceDiagram
    participant C as 客户端
    participant Ctl as DocumentTranslationController
    participant S as DocumentTranslationServiceImpl
    participant DB as MySQL
    participant M as MinIO
    participant T as 文档翻译器
    participant E as TranslationService
    C->>Ctl: POST /api/document/start/{id}
    Ctl->>S: startTranslation(id, engine, targetLanguage, translationType)
    S->>DB: 读取任务，校验 sourceFilePath
    S->>S: 扣点 app.points.document-deduction (默认 10)
    S->>DB: 状态 PROCESSING, progress 1
    S->>S: taskRunVersion++ (安全重启旧线程)
    S-->>Ctl: 返回任务
    Ctl-->>C: StartTranslationResponse (usedPoints, pointsBalance)
    Note over S: 新线程异步执行
    S->>DB: progress 20
    S->>M: 下载源文件字节
    S->>DB: progress 40/60
    S->>T: DocumentFileTranslatorFactory.forExtension(ext).translate(...)
    T->>E: 批量调用 translate/batchTranslate
    T-->>S: 译文字节 + 进度回调
    S->>M: 上传译文 translated/{uuid}-{targetLanguage}.{ext}
    S->>DB: 保存译文路径、progress=100、status=COMPLETED
    alt 处理异常
        S->>DB: status=PAUSED, statusMessage=异常信息
    end
```

关键机制：

- **扣点**：仅在任务从非 `PROCESSING` 状态启动时扣减固定点数（`app.points.document-deduction`，默认 10），扣点逻辑与文本翻译一致（点数余额优先、会员配额补足）。
- **安全重启**：每个任务维护内存版本号 `taskRunVersion`；重复点击“开始翻译”会递增版本号并重置进度，旧线程检测到版本不一致后主动终止，避免覆盖新任务进度。
- **进度更新**：`updateProgress` 保证进度单调不降；线程内阶段为 20%（准备）→ 40%（下载源文件）→ 60%（开始处理）→ 75% / 90%（整合/上传）→ 100%（完成）。
- **失败处理**：异步线程异常时将任务置为 `PAUSED` 并记录错误信息，便于重新启动。
- **查询与下载**：`GET /api/document/progress/{id}` 返回进度（其中 `totalPages`、`processingTime` 为占位模拟值）；`GET /api/document/download/{id}` 仅在 `COMPLETED` 时返回译文二进制流，`GET /api/document/download-original/{id}` 返回原始上传文档；页面下载由这两个后端流式代理接口完成（`download-url`/`original-url` 返回的 10 分钟预签名链接指向容器内 `minio:9000`，浏览器不可直接访问）。

### 5.3 文档翻译器

`DocumentFileTranslatorFactory` 按扩展名选择策略（`DocumentFileTranslator` 接口）：

| 扩展名 | 实现类 | 处理方式 |
| --- | --- | --- |
| `docx` | `DocxFileTranslator` | 遍历正文段落与表格中的 `XWPFRun` 批量翻译，仅替换文字、保留字体样式 |
| `doc` | `DocFileTranslator` | 基于 HWPF 遍历 `CharacterRun` 批量翻译，尽量保留字体与样式 |
| `pptx` | `PptxFileTranslator` | 遍历文本框 `XSLFTextRun` 批量翻译，保留样式并启用自动换行、行距调整 |
| `ppt` | `PptFileTranslator` | 基于 HSLF 遍历 `RichTextRun` 批量翻译，保留样式与排版 |
| `xlsx` | `XlsxFileTranslator` | 遍历工作簿文本单元格批量翻译，保留单元格样式 |
| `xls` | `XlsFileTranslator` | 基于 HSSF 遍历文本单元格批量翻译，保留单元格样式 |
| `pdf` | `PdfFileTranslator` | 使用 `PDFTextStripper` 按位置提取文本并批量翻译，生成叠加译文的新 PDF，跳过纯数字/日期样式文本 |
| `txt` | `TxtFileTranslator` | 按行拆分，仅翻译非空行，保留空行与基本结构 |
| 其他 | `DefaultCopyTranslator` | 原样复制（不会进入该分支，上传阶段已限制格式） |

---

## 6. 对话翻译（实时对话）

核心实现：`ChatTranslationServiceImpl`、`ChatTranslationController`、`SessionSseHub`、`SseStreamService`、`QwenChatService`。

- **会话管理**：`POST /api/chat/sessions` 创建会话（`sessionId`、`sessionName`、语言对、描述等），支持查询、更新、结束与按状态列出当前用户会话。
- **消息发送**：`POST /api/chat/messages` 保存消息后同步调用 `translateMessageSync` 完成翻译并返回 `ChatMessageResponse`。当前同步翻译使用 `mockTranslate` 演示逻辑；发送者优先取 `UserContext` 中的登录用户，否则取请求中的 `userId`/`senderId`；接收者默认 `"888"`（系统客服）。
- **SSE 流式翻译**：`GET /api/chat/sessions/{sessionId}/stream?message=&sourceLanguage=&targetLanguage=&save=` 返回 `SseEmitter`（30 秒超时），在受控线程池 `chatSseExecutor` 中执行：
  1. `save` 不为 `false` 时先保存消息并取得 `messageId`；
  2. 优先调用 `QwenTranslationService.translate`（`useTerminology=true`、`useRag=true`）得到真实译文，失败则保留同步结果；
  3. 推送事件：`start`（`{messageId}`）→ 多个 `delta`（分片文本，英文每 8 字符/120ms，其他每 16 字符/30ms）→ `done`（`{messageId, translatedText}`）；超时推送 `error` 事件。
- **事件订阅**：`GET /api/chat/sessions/{sessionId}/events` 通过 `SessionSseHub` 注册订阅，`SseStreamService.sendEventAndHub` 在向当前连接推送事件的同时广播给该会话的其他订阅者。
- **自动客服回复**：`GET /api/chat/sessions/{sessionId}/auto-reply` 先将用户消息转为英文，调用 `QwenChatService.replyAsCustomerService` 生成英文客服回复，再翻译为目标语言并通过 SSE 流式推送。
- **线程池**：`AsyncConfig.chatSseExecutor` 使用有界队列与 `CallerRunsPolicy`，参数见 `chat.sse.executor.*`（核心 8、最大 20、队列 500、线程前缀 `chat-sse-`）。
- **WebSocket**：`WebSocketConfig` 注册了 STOMP 端点 `/ws/chat` 与 `/ws/translation`（SockJS），当前前端实时流主要使用 SSE。

---

## 7. 译后润色与质量评估

### 7.1 译后润色（`POST /api/translation/polish`）

`PolishServiceImpl`：

1. 校验 `mtText` 非空；
2. 按用户（`userId`，可为空）、语言对、分类（`category`）、领域（`domain`）从术语库取前 100 条术语；
3. 构造中文系统 Prompt（专业译后编辑助理，遵守术语库与风格要求，仅输出润色后的目标语文本）与用户 Prompt（原文、机翻文本、术语表、风格提示 `style`）；
4. 调用 OpenAI 兼容 Chat Completions（`ai.dashscope.base-url`，默认 DashScope；`ai.dashscope.chat.options.model` 默认 `qwen3-max`，可由 `DASHSCOPE_BASE_URL` / `DASHSCOPE_MODEL` 覆盖为任意兼容端点与模型；云端在线翻译实测 `deepseek-v4.1-flash-1017`）；
5. 统计目标术语在润色结果中的命中次数，按 `70 + min(30, 命中数 × 2)` 估算 `qualityScore`。

### 7.2 质量评估（`POST /api/quality/assess`）

`QualityAssessmentServiceImpl` + `QualityController`：

1. 若 `sourceLanguage` 为空或 `auto`，先调用 `QwenTranslationService.detectLanguage` 自动检测；
2. 构造评估 Prompt，要求模型仅返回 JSON，包含 `overallScore`、`accuracyScore`、`fluencyScore`、`consistencyScore`、`completenessScore`、`improvementSuggestions`、`attentionPoints`、`strengths`、`assessmentDetails`；
3. DashScope 调用失败时使用启发式评估 `buildHeuristicEvaluation`，JSON 解析失败时使用兜底分值；
4. 控制器将英文改进建议本地化为中文（目标语言为中文时同时本地化关注点与优势）；
5. `save=true` 且提供 `translationRecordId` 时持久化到 `quality_assessments` 并回填翻译记录质量分。

---

## 8. 术语库

- 控制器：`TerminologyController`（`/api/terminology`），服务接口按职责拆分：
  - `TerminologyCrudService` / `TerminologyCrudServiceImpl`：术语创建、更新
  - `TerminologySearchService` / `TerminologySearchServiceImpl`：分页查询与关键字搜索
  - `TerminologyStatisticsService` / `TerminologyStatisticsServiceImpl`：统计信息（总数、分类分布、语言对分布等）
  - `TerminologyMaintenanceService` / `TerminologyMaintenanceServiceImpl`：启用/维护类操作
  - `TerminologyImportExportService` / `TerminologyImportExportServiceImpl`：导入导出占位实现
  - `TerminologyService` / `TerminologyServiceImpl`：门面，聚合以上能力并补充删除等操作
- 术语按 `createdBy`（当前登录用户 ID 字符串）隔离：列表、创建、统计均以 `UserContext.getUserId()` 作为归属。
- 术语在翻译链路的两个位置被使用：`RagService`（翻译前约束）与 `PolishServiceImpl`（译后润色术语表）。

---

## 9. 点数、会员与支付

### 9.1 点数

- `points_accounts` 保存用户点数余额，`points_transactions` 保存流水（`DEDUCT`、`ADD` 等）。
- 配置：`app.points.text-deduction`（默认 1 点/次文本翻译）、`app.points.document-deduction`（默认 10 点/个文档任务）。
- `PointsServiceImpl` 提供 `ensureAccount`、`getBalance`、`add`、`deduct`；`GET /api/points/balance` 查询当前用户余额。

### 9.2 会员

- 会员类型：`MONTHLY`（包月）、`QUARTERLY`（包季）、`YEARLY`（包年）。
- 配置：`app.membership.monthly-quota`（默认 5000，每月配额）、`app.membership.subscribe-bonus-points`（默认 5000，开通赠送点数）。
- `MembershipServiceImpl` 管理 `user_memberships` 有效期与配额消耗；`MembershipController` 提供套餐列表与直接开通（直接开通不经过支付，需登录）。
- 会员配额可在点数余额不足时补足翻译扣点（见 `performDeduction`）。

### 9.3 订单与支付

```mermaid
sequenceDiagram
    participant C as 客户端
    participant O as OrderPaymentController / Service
    participant MQ as RocketMQ (可选)
    participant CH as PaymentChannelRegistry
    participant P as 支付宝 / 微信 / 银联(Mock)
    participant DB as MySQL
    C->>O: POST /api/membership/order {userId, type}
    O->>DB: 保存 membership_orders (PENDING, 30 分钟有效)
    O->>MQ: 发送 30 分钟延迟取消消息 (失败忽略)
    O-->>C: orderNo, amount, periodQuota, expiresAt
    C->>O: POST /api/payment/prepay {orderNo, provider, method}
    O->>DB: 保存 payment_records (INITIATED)
    O->>CH: get(provider).prepayQr(...)
    CH->>P: 三方预下单 (失败则降级本地 Mock 收银台)
    P-->>C: 二维码链接 codeUrl + expiresAt
    C->>O: POST /api/payment/confirm {paymentNo}
    O->>DB: 支付记录置 SUCCESS，订单置 PAID
    O->>DB: 开通/续期会员 + 首笔支付赠送点数
    O-->>C: PaymentResponse
```

- **订单**：`OrderPaymentServiceImpl.createOrder` 生成 `MO{timestamp}` 订单号，状态 `PENDING`，有效期 30 分钟；尝试通过 `OrderCancelProducer` 发送 RocketMQ 延迟消息（延迟级别 16 = 30 分钟），发送失败不影响下单。`OrderCancelListener` 仅在 `app.mq.enabled=true` 时启用，到期且仍为 `PENDING` 的订单会被置为 `CANCELLED`。
- **支付渠道**（`PaymentChannelRegistry` 按 `PaymentProviderEnum` 注册 `PaymentChannelService` 实现）：
  - `ALIPAY`：`AlipayChannelService` 调用支付宝当面付预下单；未配置或异常时降级为 `{app.base-url}/mock/alipay/precreate?paymentNo=...`。
  - `WECHAT`：`WeChatChannelService` 通过 `NativePayService` 预下单；未配置或异常时降级为 `{app.base-url}/mock/wechat/unifiedorder?paymentNo=...`。
  - `UNIONPAY`：`UnionPayChannelService` 占位实现，返回 `unionpay://qr?paymentNo=...`。
- **支付确认**：`POST /api/payment/confirm` 与 `POST /api/payment/pay` 当前为**模拟支付**逻辑（直接置成功并开通会员），不校验第三方签名；正式环境需接入支付宝 / 微信异步通知验签与回调处理。
- **支付完成收尾** `finalizeSuccessPayment`：订单置 `PAID`、记录 `paidAt`/`paymentCount`/`latestPaymentId`，设置会员起止时间，按 `月配额 × 月数` 开通会员；仅首笔成功支付（`paymentCount == 0`）赠送点数。

---

## 10. 降级与容错策略

| 场景 | 策略 | 位置 |
| --- | --- | --- |
| 语言检测 Qwen 失败 | 尝试阿里云 MT 检测 → Mock 检测 | `TranslationServiceImpl.detectLanguage` |
| 翻译引擎失败 | 外层捕获异常，返回 `status=ERROR` 的响应与 `errorMessage` | `TranslationServiceImpl.translate` |
| 未识别的引擎名 | 走 Mock 演示翻译 | `TranslationServiceImpl.translate` |
| RAG 构建失败 | 记录警告日志，继续翻译 | `TranslationServiceImpl.translate` |
| 质量评估 DashScope 失败 | 使用启发式评估 / 兜底分值 | `QualityAssessmentServiceImpl.assess` |
| 润色 DashScope 失败 | 返回原始 `mtText` 并带错误信息/空润色 | `PolishServiceImpl.polish` |
| 文档翻译线程异常 | 任务置为 `PAUSED`，记录错误信息，可重新启动 | `DocumentTranslationServiceImpl.startTranslation` |
| 支付渠道未配置/失败 | 降级本地 Mock 收银台页面 | `AlipayChannelService` / `WeChatChannelService` |
| RocketMQ 不可用 | 捕获异常不阻断下单；`app.mq.enabled=false` 时不启用监听 | `OrderCancelProducer` / `OrderCancelListener` |
| MinIO 桶不存在 | 启动时自动检查并创建桶，失败仅告警 | `MinioConfig` |

---

## 11. 扩展指南

### 新增翻译引擎

1. 实现 `service/translation/ThirdPartyTranslator` 接口（`translate`、`detectLanguage`、`getEngineCode`）。
2. 在 `TranslationServiceImpl.translate` 的引擎路由分支中增加对应判断（或抽象为策略映射）。
3. 在 `getAvailableEngines()` 中暴露引擎代码。

### 新增文档格式

1. 实现 `service/file/DocumentFileTranslator`（输入源文件字节，输出译文文件字节，通过 `progressCallback` 上报进度）。
2. 在 `DocumentFileTranslatorFactory.forExtension` 中注册扩展名；如需开放上传，同步更新 `DocumentTypeEnum`（若为新枚举）与 `DocumentTranslationServiceImpl.isDocumentFormatSupported` 的格式列表。

### 新增支付渠道

1. 在 `PaymentProviderEnum` / `PaymentMethodEnum` 中增加枚举值。
2. 实现 `payment/PaymentChannelService`（`provider()` + `prepayQr()`），注册为 Spring Bean，`PaymentChannelRegistry` 会自动收集。
3. 如涉及真实回调，补充异步通知接口与签名校验，并替换当前模拟确认逻辑。

### 接入真实 Embedding

- 引入 Spring AI Embedding 模型并注册 `EmbeddingModel` Bean 后，`RagService.rankByEmbedding` 会自动启用语义相似度排序；未注册时回退关键词检索。

---

## 12. AI Agent 子系统（课程作业改造新增）

### 12.1 组件

| 组件 | 文件 | 说明 |
| --- | --- | --- |
| Agent 控制器 | `controller/AgentController.java` | `/api/agent/tasks`、`/tasks/{id}`、`/tools`、`/stream`（SSE）；位于 `/api/**` 自动鉴权 |
| Agent 服务 | `service/AgentService.java`、`service/impl/AgentServiceImpl.java` | 登录校验、任务创建、历史/详情归属校验、DTO 映射、SSE 生命周期（复用 `chatSseExecutor`） |
| 编排器 | `service/agent/AgentOrchestrator.java` | 规划-工具调用-观察-收敛循环；规则降级；最大步数保护；步骤落库；观察结果汇总 |
| LLM 客户端 | `service/agent/llm/DashscopeChatClient.java` | OpenAI 兼容 Chat Completions（`tools`/`tool_calls`/`usage`），复用 `ai.dashscope.base-url/api-key` 与 **`ai.dashscope.agent-model`（`DASHSCOPE_AGENT_MODEL`，为空回退 `DASHSCOPE_MODEL`）**，超时 60s，异常统一 `AgentLlmException`；已用百炼 MaaS 端点 Agent 专用模型 `deepseek-v4.1-flash-1214` 实测多步 function calling（在线翻译等普通能力使用 `DASHSCOPE_MODEL=deepseek-v4.1-flash-1017`） |
| 规则规划器 | `service/agent/RuleBasedPlanner.java` | 无 Key/模型异常时的关键词意图路由、文本与目标语言抽取、`{{tool.field}}` 占位符计划 |
| 工具协议与注册表 | `service/agent/tool/AgentTool.java`、`AgentToolRegistry.java`、`ToolInput.java` | JSON Schema 参数声明；Spring 自动收集工具并转换为 OpenAI tools；入参校验辅助 |
| 7 个工具 | `service/agent/tool/*.java` | `translate_text`、`detect_language`、`search_terminology`、`add_terminology`、`assess_quality`、`polish_text`、`get_points` |
| 数据模型 | `entity/AgentTask.java`、`AgentStep.java`、`repository/AgentTaskRepository.java`、`AgentStepRepository.java`、`database/04_agent_tables.sql` | 任务汇总与步骤时间线；会话历史窗口查询；归属查询 |
| 配置 | `config/AgentProperties.java`、`application.yml`（`app.agent.*`） | `max-steps=6`、`timeout-seconds=60`、`history-window=10`、`max-tool-result-chars=4000` |

### 12.2 执行流程

1. `AgentServiceImpl` 由 `UserContext` 取 `userId`，创建 `AgentTask(status=RUNNING)`，构造 `AgentContext`（服务端注入用户/会话/任务 ID）。
2. `AgentOrchestrator.execute`：
   - 组装系统 Prompt（角色、工具清单、5 条规则）+ 同用户同 `sessionId` 最近 `history-window` 条已完成任务 + 当前消息；
   - 若未配置 `DASHSCOPE_API_KEY` → 直接规则降级；
   - 否则循环最多 `max-steps` 次：调用 `DashscopeChatClient.chat`，若返回 `tool_calls` 则记录 PLAN → 逐个保存 TOOL_CALL、执行工具、保存 TOOL_RESULT（失败/非法 JSON/未知工具均写 FAILED 并回填 `{"error":...}`）→ 工具结果作为 `role=tool` 回填；无 `tool_calls` 则收敛为最终答复；
   - `AgentLlmException`：尚无观察结果 → 规则降级；已有观察结果 → 模板汇总；超过最大步数 → 任务 FAILED（ERROR 步骤）；
   - 保存 FINAL 步骤并回填任务汇总字段。
3. 工具默认行为要点：`translate_text` 无 Key 时默认 `MOCK` 引擎、点数/配额不足时自动匿名重试；`assess_quality` 调用失败时使用本地启发式评估（`degraded=true`）。
4. SSE：`GET /api/agent/stream` 在 `chatSseExecutor` 线程执行，事件 `plan` / `tool_call` / `tool_result` / `final` / `error`（JSON 数据并带 `taskId`），超时 120s。
5. 页面：`templates/agent.html`（复用 `layout/base`），展示输入/快捷示例、答复卡片、步骤时间线（入出参折叠）、历史任务分页（上一页/下一页）、可用工具清单及当前 `DASHSCOPE_AGENT_MODEL` 模型名；顶部导航提供“AI 智能体”入口（原未使用的 `fragments/sidebar.html` 已移除）。

### 12.3 相关接口与配置

- 接口详情见 `docs/API.md` 第 12 节；配置项见 `docs/CONFIGURATION.md`；表结构见 `docs/DATABASE.md` 1.11 节。
- 容器化：根目录 `Dockerfile`（多阶段，非 root，`HEALTHCHECK /actuator/health`，默认 `prod` profile）、`docker-compose.yml`（mysql/redis/minio/app + 健康检查 + 初始化 SQL 挂载）、`.env.example`、`application-prod.yml`。
- 横切：`pom.xml` 已引入 `spring-boot-starter-actuator` 与 `micrometer-registry-prometheus`，`/actuator/health`、`/actuator/metrics`、`/actuator/prometheus` 可用；生产环境需通过网络层限制 `/actuator/**` 访问。

### 12.4 测试

- `DashscopeChatClientTest`(6)、`RuleBasedPlannerTest`(8)、`AgentToolRegistryTest`(3)、`AgentOrchestratorTest`(7)、`AgentServiceImplTest`(8) 共 32 个新增单测；连同既有 3 个文档翻译器测试共 35 个测试，全部离线通过。
- 业务文档与课程交付文档见 `deliverables/`（01~10 与 Word/PPTX 生成物）。
