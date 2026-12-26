# API 接口文档

- **Base URL**：`http://localhost:7002`（默认端口，可通过 `server.port` 修改）
- **数据格式**：除文件上传（`multipart/form-data`）与 SSE（`text/event-stream`）外，均为 `application/json`
- **时间格式**：`yyyy-MM-dd HH:mm:ss`（`JacksonConfig` 统一配置）
- **认证方式**：请求头 `Authorization: Bearer <token>`，或 Cookie `auth_token=<token>`（登录接口返回的 `token`）

> 除 `/api/auth/**`、`/api/payment/**`、`/api/membership/order`、`/api/membership/order/**` 外，所有 `/api/**` 接口均会被 `AuthTokenInterceptor` 鉴权，未登录返回 HTTP 401：
>
> ```json
> { "code": 401, "message": "Missing token" }
> ```

## 统一响应格式

普通 REST 接口的响应由 `ApiResponseAdvice` 包装（`byte[]` 下载与 SSE 不包装）：

```json
{
  "success": true,
  "message": null,
  "data": { },
  "error": null
}
```

错误示例：

```json
{
  "success": false,
  "message": "非法参数",
  "error": "ILLEGAL_ARGUMENT",
  "data": "手机号不能为空"
}
```

| HTTP 状态码 | 触发场景 | `error` 示例 |
| --- | --- | --- |
| 400 | 参数校验失败、`IllegalArgumentException` | `VALIDATION_ERROR`、`ILLEGAL_ARGUMENT` |
| 401 | 未登录 / 令牌无效（拦截器直接返回） | — |
| 402 | 点数与会员配额不足（`InsufficientPointsException`） | `INSUFFICIENT_POINTS` |
| 409 | 非法状态（`IllegalStateException`，如订单已支付/已过期） | `ILLEGAL_STATE` |
| 413 | 上传文件超过大小限制 | `FILE_TOO_LARGE` |
| 500 | 未捕获异常 | `INTERNAL_ERROR` |

---

## 1. 认证 `/api/auth`

### 1.1 手机号 + 密码注册

`POST /api/auth/register/phone`

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `phone` | string | 是 | 正则 `^\+?[0-9]{6,20}$` |
| `password` | string | 是 | 6–64 位 |
| `nickname` | string | 否 | 最长 100 字符 |

```json
{ "phone": "13800000000", "password": "secret123", "nickname": "小明" }
```

响应 `data`（`AuthUserResponse`）：`id`、`username`、`phone`、`nickname`、`avatarUrl`、`role`、`status`。

> 用户名默认等于手机号，邮箱生成为 `{数字}@local.invalid`（满足数据库非空约束）。

### 1.2 手机号 + 密码登录

`POST /api/auth/login/phone`

```json
{ "phone": "13800000000", "password": "secret123" }
```

响应 `data`（`LoginResponse`）：

```json
{
  "user": { "id": 1, "username": "13800000000", "phone": "13800000000", "nickname": "小明", "avatarUrl": null, "role": "USER", "status": "ACTIVE" },
  "token": "eyJhbGciOiJIUzI1NiJ9...",
  "expiresIn": 604800
}
```

### 1.3 发送验证码

- 登录验证码：`POST /api/auth/code/phone`
- 注册验证码：`POST /api/auth/code/register`

请求体：`{ "phone": "13800000000" }`

响应 `data`（`SendCodeResponse`）：`{ "sent": true, "cooldownSeconds": 60, "expiresInSeconds": 300, "message": "验证码已发送" }`

> 当前为演示实现：验证码不会真实发送短信，而是以 `[DEV] 已生成登录验证码` 形式输出到后端日志。验证码 6 位数字、5 分钟有效、60 秒冷却，仅保存在单机内存中。

### 1.4 手机号 + 验证码登录

`POST /api/auth/login/phone-code`

```json
{ "phone": "13800000000", "password": "secret123", "code": "123456" }
```

- `code` 必填（4–8 位数字）；
- `password` 可选：若提供则同时校验密码（双重验证），不提供则仅凭验证码登录。

响应同 `LoginResponse`。

### 1.5 手机号 + 验证码注册

`POST /api/auth/register/phone-code`

```json
{ "phone": "13800000000", "password": "secret123", "nickname": "小明", "code": "123456" }
```

响应同 `AuthUserResponse`。

### 1.6 退出登录

`POST /api/auth/logout`

响应 `data`（`LogoutResponse`）：`{ "success": true, "message": "已退出登录" }`。服务端删除 Redis 会话并清除 `auth_token` Cookie。

---

## 2. 文本翻译 `/api/translation`

### 2.1 文本翻译

`POST /api/translation/translate`

请求体（`TranslationRequest`）：

| 字段 | 类型 | 必填 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| `sourceText` | string | 是 | — | 源文本，最长 10000 字符 |
| `sourceLanguage` | string | 是 | — | 源语言代码，长度 2–10（如 `zh`、`en`） |
| `targetLanguage` | string | 是 | — | 目标语言代码 |
| `translationType` | string | 否 | `TEXT` | 翻译类型 |
| `translationEngine` | string | 否 | `ALIBABA_CLOUD` | `ALIBABA_CLOUD`、`QWEN`；其他值走 Mock 演示引擎 |
| `useTerminology` | boolean | 否 | `true` | 是否启用术语库 / 术语约束 |
| `useRag` | boolean | 否 | `true` | 是否启用 RAG 上下文构建 |
| `ragTopK` | int | 否 | `5` | RAG 检索 TopK |
| `domain` | string | 否 | — | 领域标签（用于术语匹配） |
| `userId` | long | 否 | — | 未传时由服务端自动填充当前登录用户 ID（`UserContext`）；无登录上下文且未传时不扣点、不归属用户 |
| `needQualityAssessment` | boolean | 否 | `false` | 是否需要质量评估 |
| `priority` | int | 否 | `1` | 优先级 |
| `clientInfo` / `requestSource` | object / string | 否 | — | 客户端信息与来源 |

```json
{
  "sourceText": "人工智能正在改变世界",
  "sourceLanguage": "zh",
  "targetLanguage": "en",
  "translationEngine": "QWEN",
  "useTerminology": true,
  "useRag": true
}
```

响应 `data`（`TranslationResponse`）：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `translationId` | long | 翻译记录 ID（取决于记录保存逻辑，可能为 `null`） |
| `sourceText` / `translatedText` | string | 原文 / 译文 |
| `sourceLanguage` / `targetLanguage` | string | 语言对 |
| `translationType` / `translationEngine` | string | 翻译类型 / 实际引擎 |
| `processingTime` | long | 处理耗时（毫秒） |
| `characterCount` | int | 字符数 |
| `usedTerminology` | boolean | 是否使用术语库 |
| `status` | string | `COMPLETED` / `ERROR` |
| `qualityScore` / `confidence` / `terminologyCount` | number / int | 质量分、置信度、术语命中数（引擎提供时） |
| `errorMessage` | string | 失败原因（`status=ERROR` 时） |
| `createdAt` | datetime | 创建时间 |
| `usedPoints` | long | 本次扣点 |
| `pointsBalance` | long | 扣点后余额 |

> 注意：扣点不足（`InsufficientPointsException`）等异常会被服务层捕获，接口仍返回 HTTP 200，但 `data.status = "ERROR"`、`data.errorMessage` 为错误描述。未命中的 `userId` 可匿名翻译。

### 2.2 批量翻译

`POST /api/translation/batch-translate`

请求体：`TranslationRequest` 数组。响应 `data`：`TranslationResponse` 数组。

### 2.3 语言检测

`POST /api/translation/detect-language`

请求体为**原始 JSON 字符串**（不是对象），最长 1000 字符：

```json
"Hello, how are you?"
```

响应 `data`（`LanguageDetectionResponse`）：`language`、`languageName`、`confidence`、`success`、`processingTime`、`errorMessage`。

### 2.4 支持的语言

`GET /api/translation/supported-languages`

响应 `data`：`SupportedLanguageResponse[]`

```json
[{ "languageCode": "zh", "languageName": "中文", "nativeName": "中文", "isActive": true, "sortOrder": 0 }]
```

当前支持：`zh`、`en`、`ja`、`ko`、`fr`、`de`、`es`、`ru`、`ar`、`pt`。

### 2.5 可用引擎

`GET /api/translation/engines`

响应 `data`：`["ALIBABA_CLOUD", "QWEN", "TENCENT", "GOOGLE", "MICROSOFT", "DEEPL"]`（后四项当前未接入真实服务，会走 Mock 逻辑）。

### 2.6 检查语言对

`GET /api/translation/check-language-pair?sourceLanguage=zh&targetLanguage=en`

响应 `data`：`{ "sourceLanguage": "zh", "targetLanguage": "en", "supported": true }`

### 2.7 译后润色

`POST /api/translation/polish`

请求体（`PolishRequest`）：

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `mtText` | string | 是 | 机器翻译结果 |
| `sourceText` | string | 否 | 原文（用于上下文） |
| `sourceLanguage` / `targetLanguage` | string | 否 | 语言代码（用于筛选术语库） |
| `category` / `domain` | string | 否 | 术语分类 / 领域 |
| `style` | string | 否 | 风格提示（正式 / 口语 / 学术等） |
| `userId` | string | 否 | 按用户筛选术语库 |

响应 `data`（`PolishResponse`）：

```json
{
  "polishedText": "...",
  "termHits": [{ "term": "人工智能", "count": 1 }],
  "appliedTermsCount": 1,
  "qualityScore": 72.0,
  "errorMessage": null
}
```

> 依赖 DashScope，未配置 `DASHSCOPE_API_KEY` 时 `errorMessage` 会返回配置提示并保留原文。

### 2.8 健康检查

`GET /api/translation/health`

响应 `data`：`{ "timestamp": 1760000000000, "service": "Translation Service", "version": "1.0.0" }`

### 2.9 翻译历史（需登录，按当前用户隔离）

- `GET /api/translation/history?page=0&size=10&keyword=&sourceLanguage=&targetLanguage=&engine=&days=`：分页查询本人翻译历史（`Page<TranslationRecord>`，含 `content / totalElements / totalPages / number / size`）；`keyword` 同时匹配源文本与译文，`days` 表示最近 N 天。
- `GET /api/translation/history/{id}`：查看单条记录详情（仅本人）。
- `POST /api/translation/history/{id}/retranslate?engine=QWEN`：重新翻译并生成新记录（成功扣 1 点；未传 `engine` 时沿用原引擎，原引擎非 `QWEN`/`ALIBABA_CLOUD` 时使用 `QWEN`）。
- `DELETE /api/translation/history/{id}`：删除单条记录（仅本人）。
- `DELETE /api/translation/history`：清空当前用户全部翻译历史，返回 `{ "deleted": n }`。
- 非本人记录统一返回 400 `翻译记录不存在`；未登录返回 401。页面 `/history` 已接入以上接口（Apple 风格界面）。

---

## 3. 文档翻译 `/api/document`

需登录。支持格式：`pdf`、`doc`、`docx`、`xls`、`xlsx`、`ppt`、`pptx`、`txt`（单文件最大 50MB，请求最大 100MB）。

### 3.1 上传文档并创建任务

`POST /api/document/upload`（`multipart/form-data`）

| 字段 | 类型 | 必填 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| `file` | file | 是 | — | 文档文件 |
| `sourceLanguage` | string | 是 | — | 源语言（如 `zh`、`auto`） |
| `targetLanguage` | string | 是 | — | 目标语言 |
| `translationType` | string | 否 | `STANDARD` | `STANDARD` / `PROFESSIONAL` / `FAST` / `ACCURATE` |
| `translationEngine` | string | 否 | `google` | 建议传 `ALIBABA_CLOUD` 或 `QWEN` |
| `useTerminology` | boolean | 否 | `false` | 是否使用术语库 |
| `priority` | int | 否 | `5` | 优先级 |

响应 `data`：`DocumentTranslation` 实体（`id`、`originalFilename`、`fileSize`、`fileType`、`sourceLanguage`、`targetLanguage`、`translationType`、`translationEngine`、`useTerminology`、`status: "PENDING"`、`progress: 0`、`sourceFilePath` 等）。上传阶段不扣点。

### 3.2 启动 / 重启翻译任务

`POST /api/document/start/{id}`

Query 参数（均可选）：`translationEngine`、`targetLanguage`、`translationType`。

响应 `data`（`StartTranslationResponse`）：`id`、`originalFilename`、`fileSize`、`sourceLanguage`、`targetLanguage`、`translationEngine`、`status`（`PROCESSING`）、`progress`、`createdAt`、`usedPoints`（10）、`pointsBalance`。

> 启动时扣除固定点数（`app.points.document-deduction`，默认 10），点数不足时优先使用会员配额，均不足返回 402；任务异步执行，对 `PROCESSING` 中的任务再次调用会安全重启并终止旧线程。

### 3.3 任务列表

`GET /api/document/list?status=&page=0&size=20`

- `status` 可选：`PENDING` / `PROCESSING` / `PAUSED` / `COMPLETED` / `FAILED` / `CANCELLED`
- 仅返回当前登录用户的记录，按 `createdAt` 倒序；响应 `data` 为 Spring `Page<DocumentTranslation>`。

### 3.4 查询进度

`GET /api/document/progress/{id}`

响应 `data`（`DocumentProgressResponse`）：

```json
{
  "documentId": 1, "taskId": 1, "fileName": "demo.docx",
  "progress": 100, "status": 5, "statusMessage": "文档翻译完成，可下载",
  "totalPages": 10, "processedPages": 10,
  "processingTime": 45000, "translationEngine": "ALIBABA_CLOUD"
}
```

> `status` 为 `ProcessingStatusEnum.value`：`1=PENDING`、`2=UPLOADING`、`3=PROCESSING`、`4=PAUSED`、`5=COMPLETED`、`6=FAILED`、`7=CANCELLED`。`totalPages`、`processingTime` 等部分字段当前为演示值。

### 3.5 下载译文

- `GET /api/document/download/{id}`：直接返回译文二进制流（`Content-Disposition: attachment; filename="download.<ext>"; filename*=UTF-8''translated_<原名>`），未完成时返回 404/错误；**不包装为 ApiResponse**。
- `GET /api/document/download-original/{id}`：返回原始上传文档二进制流（附件名为原文件名，支持中文 `filename*`）；前端“下载原件”使用。
- `GET /api/document/download-url/{id}`：返回预签名下载链接，`{ "url": "...", "filename": "demo.docx" }`（10 分钟有效）。**注意**：容器化部署时预签名 URL 的主机是应用配置的对象存储地址（`http://minio:9000`），浏览器无法直连；页面导出/下载请使用上面的 `/download/{id}` 与 `/download-original/{id}`。
- `GET /api/document/original-url/{id}`：返回原文件预签名下载链接（同上，仅适用于浏览器可直连 S3 端点的部署）。

### 3.6 删除任务

`DELETE /api/document/delete/{id}`

响应 `data`：`{ "id": 1, "success": true }`

---

## 4. 对话翻译 `/api/chat`

需登录。除特殊说明外均返回 `ChatSessionResponse` / `ChatMessageResponse`。

### 4.1 会话

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `POST` | `/api/chat/sessions` | 创建会话，请求体 `CreateChatSessionRequest` |
| `GET` | `/api/chat/sessions?status=ACTIVE` | 当前用户的会话列表（`ACTIVE` / `INACTIVE` / `ENDED` / `ARCHIVED`） |
| `GET` | `/api/chat/sessions/{sessionId}` | 会话详情 |
| `PUT` | `/api/chat/sessions/{sessionId}` | 更新会话（`sessionName`、`sourceLanguage`、`targetLanguage`、`description`） |
| `POST` | `/api/chat/sessions/{sessionId}/end` | 结束会话 |

`CreateChatSessionRequest`：`sessionName`、`sourceLanguage`、`targetLanguage`、`createdBy`、`description`。

`ChatSessionResponse`：`sessionId`、`sessionName`、`sourceLanguage`、`targetLanguage`、`createdBy`、`createdAt`、`status`、`participantCount`、`messageCount`、`lastActivity`、`description`。

### 4.2 消息

- `GET /api/chat/sessions/{sessionId}/messages?page=0&size=20`：分页消息列表，返回 `ChatMessageResponse[]`。
- `POST /api/chat/messages`：发送消息（同步翻译），请求体 `SendChatMessageRequest`：

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `sessionId` | string | 是 | 会话 ID（不存在时自动创建会话） |
| `message` | string | 是 | 消息内容 |
| `sourceLanguage` / `targetLanguage` | string | 建议 | 源 / 目标语言 |
| `messageType` | int | 否 | 默认 `0`，为 `MessageTypeEnum.values()` 下标：`0=TEXT`、`1=IMAGE`、`2=FILE`、`3=VOICE`、`4=SYSTEM` |
| `useTerminology` | boolean | 否 | 是否使用术语库 |
| `translationEngine` | string | 否 | 翻译引擎 |
| `userId` / `userName` / `senderId` / `receiverId` | — | 否 | 发送者优先取登录用户；接收者默认 `"888"`（系统客服） |

响应 `data`（`ChatMessageResponse`）：`messageId`、`sessionId`、`userId`、`userName`、`originalText`、`translatedText`、`sourceLanguage`、`targetLanguage`、`sentAt`、`messageType`、`readBy`。

### 4.3 SSE 流式翻译

`GET /api/chat/sessions/{sessionId}/stream?message=Hello&sourceLanguage=en&targetLanguage=zh&save=true`

| 参数 | 必填 | 说明 |
| --- | --- | --- |
| `message` | 是 | 待翻译文本 |
| `sourceLanguage` / `targetLanguage` | 是 | 语言（支持中文名或语言代码） |
| `userId` / `userName` | 否 | 保存消息时使用；未提供时默认 `888` / `用户888` |
| `save` | 否 | 默认 `true`；`false` 时仅翻译不入库 |

响应 `Content-Type: text/event-stream`，事件序列：

```text
event:start
data:{"messageId":"123"}

event:delta
data:你好                # 纯文本分片，按 chunkSize 切分逐段推送

event:done
data:{"messageId":"123","translatedText":"你好"}
```

`start` 与 `done` 的 `data` 为 JSON 字符串，`delta` 的 `data` 为译文分片纯文本（英文每 8 字符约 120ms，其他语言每 16 字符约 30ms）。

超时（30s）时推送 `event:error` / `data:timeout`。

- `GET /api/chat/sessions/{sessionId}/events`：订阅会话事件流（`SessionSseHub` 广播）。
- `GET /api/chat/sessions/{sessionId}/auto-reply?message=&sourceLanguage=&targetLanguage=&userId=&save=`：调用通义千问生成客服回复并翻译后，以 SSE 流式推送。

> SSE 接口不会被 `ApiResponseAdvice` 包装。

---

## 5. 术语库 `/api/terminology`

需登录；术语按当前登录用户隔离。

### 5.1 分页查询

`GET /api/terminology?keyword=&sourceLanguage=&targetLanguage=&category=&domain=&page=0&size=10`

响应 `data`（`TerminologyListResponse`）：

```json
{
  "data": [
    {
      "id": 1, "sourceTerm": "人工智能", "targetTerm": "Artificial Intelligence",
      "sourceLanguage": "zh", "targetLanguage": "en", "category": "TECHNOLOGY",
      "domain": "AI", "usageCount": 0, "isActive": true, "createdBy": "1",
      "createdAt": "2026-01-01 10:00:00", "updatedAt": "2026-01-01 10:00:00"
    }
  ],
  "page": 0, "size": 10, "totalPages": 1, "totalElements": 1
}
```

`category` 取值：`TECHNOLOGY`、`BUSINESS`、`MEDICAL`、`LEGAL`、`FINANCE`、`EDUCATION`、`SCIENCE`、`GENERAL`。

### 5.2 创建术语

`POST /api/terminology`

| 字段 | 必填 | 说明 |
| --- | --- | --- |
| `sourceTerm` | 是 | 源术语 |
| `targetTerm` | 是 | 目标术语 |
| `sourceLanguage` | 是 | 源语言代码 |
| `targetLanguage` | 是 | 目标语言代码 |
| `category` | 否 | 默认 `GENERAL` |
| `domain` | 否 | 领域 |
| `definition` / `context` | 否 | 定义 / 上下文 |

响应 `data`：创建的 `TerminologyEntry`。

### 5.3 更新术语

`PUT /api/terminology/{id}`

请求体字段：`sourceTerm`、`targetTerm`、`category`、`domain`、`definition`。响应 `data`：更新后的 `TerminologyEntry`。

### 5.4 删除术语

`DELETE /api/terminology/{id}`

响应 `data`：`{ "id": 1, "success": true }`

### 5.5 术语统计

`GET /api/terminology/stats?createdBy=`

响应 `data`（`TerminologyStatsResponse`）：

```json
{
  "totalEntries": 120,
  "categoryCounts": [{ "category": "TECHNOLOGY", "count": 40 }],
  "languagePairCounts": [{ "sourceLanguage": "zh", "targetLanguage": "en", "count": 60 }],
  "totalTerms": 120,
  "categoryCount": 5
}
```

---

## 6. 质量评估 `/api/quality`

### 6.1 评估译文质量

`POST /api/quality/assess`

请求体（`QualityAssessmentRequest`）：

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `sourceText` | string | 是 | 源文本 |
| `targetText` | string | 是 | 译文 |
| `sourceLanguage` | string | 否 | 可为空或 `auto`，自动检测 |
| `targetLanguage` | string | 是 | 目标语言 |
| `mode` | string | 否 | 默认 `AUTOMATIC` |
| `translationRecordId` | long | 否 | 关联的翻译记录 ID |
| `save` | boolean | 否 | 默认 `false`；为 `true` 且提供 `translationRecordId` 时持久化 |
| `dimensions` | string[] | 否 | 评估维度 |

响应 `data`（`QualityAssessmentResponse`）：

```json
{
  "overallScore": 92,
  "accuracyScore": 95,
  "fluencyScore": 90,
  "consistencyScore": 92,
  "completenessScore": 91,
  "improvementSuggestions": ["术语使用需更一致"],
  "attentionPoints": ["专有名词核对"],
  "strengths": ["整体可读性良好"],
  "assessmentDetails": {},
  "assessmentTime": 1830,
  "assessmentEngine": "QWEN",
  "qualityLevel": "优秀",
  "detectedSourceLanguage": "zh"
}
```

> DashScope 未配置或调用失败时会使用启发式评估结果，不会直接抛出异常。

---

## 7. 点数 `/api/points`

### 7.1 查询余额

`GET /api/points/balance`

响应 `data`：`{ "balance": 4990 }`

---

## 8. 会员 `/api/membership`

| 方法 | 路径 | 鉴权 | 说明 |
| --- | --- | --- | --- |
| `GET` | `/api/membership/plans` | 需要 | 套餐列表 |
| `POST` | `/api/membership/subscribe` | 需要 | 直接开通 / 续订会员（不经过支付） |
| `POST` | `/api/membership/order` | 公开 | 创建会员订单 |
| `GET` | `/api/membership/order/{orderNo}` | 公开 | 查询订单详情 |
| `GET` | `/api/membership/orders` | 需要 | 当前用户订单列表 |

### 8.1 套餐列表

`GET /api/membership/plans`

响应 `data`：

```json
[
  { "type": 0, "name": "包月会员", "price": 49, "monthlyQuota": 5000 },
  { "type": 1, "name": "包季会员", "price": 139, "monthlyQuota": 5000 },
  { "type": 2, "name": "包年会员", "price": 299, "monthlyQuota": 5000 }
]
```

`type` 为 `MembershipTypeEnum` 序号：`0=MONTHLY`、`1=QUARTERLY`、`2=YEARLY`。

### 8.2 直接开通会员

`POST /api/membership/subscribe`

```json
{ "userId": 5, "type": 0 }
```

响应 `data`：`UserMembership`（`id`、`userId`、`type`、`status`、`startAt`、`endAt`、`periodQuota`、`periodUsed` 等），并赠送 `app.membership.subscribe-bonus-points` 点数。

### 8.3 创建订单

`POST /api/membership/order`

```json
{ "userId": 5, "type": "MONTHLY" }
```

`type` 为枚举名：`MONTHLY` / `QUARTERLY` / `YEARLY`（订单价格：49.00 / 139.00 / 299.00 CNY，与前端会员页展示的套餐价一致）。

响应 `data`（`CreateOrderResponse`）：

```json
{
  "orderNo": "MO1765000000000", "userId": 5, "type": "MONTHLY",
  "months": 1, "amount": 49.00, "currency": "CNY", "periodQuota": 5000,
  "createdAt": "2026-01-01 10:00:00", "expiresAt": "2026-01-01 10:30:00"
}
```

### 8.4 订单详情

`GET /api/membership/order/{orderNo}` → `OrderDetailResponse`（`orderNo`、`userId`、`accountId`、`accountName`、`type`、`months`、`amount`、`currency`、`status`、`periodQuota`、`paidAt`、`startAt`、`endAt`、`createdAt`、`expiresAt`）

### 8.5 我的订单

`GET /api/membership/orders` → `{ "data": [ { "orderNo", "userId", "type", "months", "amount", "currency", "status", "paidAt", "createdAt", "expiresAt" } ] }`

---

## 9. 支付 `/api/payment`

需登录？**否**（`/api/payment/**` 在鉴权白名单中，供收银台与扫码确认使用）。

### 9.1 扫码预下单

`POST /api/payment/prepay`

```json
{ "orderNo": "MO1765000000000", "provider": "ALIPAY", "method": "ALIPAY_QR" }
```

- `provider`：`ALIPAY` / `WECHAT` / `UNIONPAY`（另有 `STRIPE`、`PAYPAL`、`OTHER` 枚举但未注册渠道）
- `method`：`ALIPAY_APP` / `ALIPAY_QR` / `WECHAT_APP` / `WECHAT_QR` / `UNIONPAY_QR` / `CREDIT_CARD` / `BANK_TRANSFER` / `OTHER`

响应 `data`（`PaymentPrepayResponse`）：

```json
{
  "orderNo": "MO1765000000000", "paymentNo": "PR1765000001000",
  "codeUrl": "https://qr.alipay.com/... 或 http://localhost:7002/mock/alipay/precreate?paymentNo=...",
  "expiresAt": "2026-01-01 10:15:00", "provider": "ALIPAY", "method": "ALIPAY_QR"
}
```

未配置真实支付参数或调用失败时，`codeUrl` 会降级为本地 Mock 收银台链接（`app.base-url` + `/mock/alipay/precreate` 或 `/mock/wechat/unifiedorder`）。

### 9.2 直接支付（模拟）

`POST /api/payment/pay`，请求体同 `prepay`（`orderNo`、`provider`、`method`）。

直接生成成功支付记录、更新订单为 `PAID` 并开通会员。

### 9.3 确认支付（模拟回调）

`POST /api/payment/confirm`

```json
{ "paymentNo": "PR1765000001000" }
```

将对应支付记录置为 `SUCCESS` 并完成订单收尾（开通会员、首笔赠送点数）。

响应 `data`（`PaymentResponse`）：`paymentNo`、`transactionNo`、`orderNo`、`paidAt`、`amount`、`currency`、`provider`、`status`、`userId`、`type`、`months`、`periodQuota`、`startAt`、`endAt`。

> 安全提示：`pay` / `confirm` 为演示用模拟支付，未校验第三方签名与回执，生产环境必须替换为官方异步通知验签流程。

---

## 10. 页面路由（非 API）

由 `PageController` 提供，返回 Thymeleaf 页面（无需登录即可打开，但页面内接口需要登录）：

`/`、`/translate`、`/translate/batch`、`/document`、`/terminology`、`/chat`、`/agent`、`/history`、`/quality`、`/statistics`、`/settings`、`/profile`、`/login`、`/api-keys`（API 调用说明）、`/help`、`/api-docs`、`/feedback`、`/about`、`/contact`、`/moments`、`/membership`、`/membership/success`、`/membership/pay`、`/orders`、`/orders/{orderNo}`、`/mock/alipay/precreate`、`/mock/wechat/unifiedorder`。

---

## 11. 枚举速查

| 枚举 | 取值 |
| --- | --- |
| `MembershipTypeEnum` | `MONTHLY`、`QUARTERLY`、`YEARLY` |
| `MembershipStatusEnum` | `ACTIVE`、`EXPIRED`、`CANCELLED` |
| `OrderStatusEnum` | `PENDING`、`PAID`、`CANCELLED`、`REFUNDED` |
| `PaymentStatusEnum` | `INITIATED`、`SUCCESS`、`FAILED`、`REFUNDED`、`CANCELLED` |
| `PaymentProviderEnum` | `ALIPAY`、`WECHAT`、`UNIONPAY`、`STRIPE`、`PAYPAL`、`OTHER` |
| `PaymentMethodEnum` | `ALIPAY_APP`、`ALIPAY_QR`、`WECHAT_APP`、`WECHAT_QR`、`UNIONPAY_QR`、`CREDIT_CARD`、`BANK_TRANSFER`、`OTHER` |
| `ProcessingStatusEnum` | `PENDING(1)`、`UPLOADING(2)`、`PROCESSING(3)`、`PAUSED(4)`、`COMPLETED(5)`、`FAILED(6)`、`CANCELLED(7)` |
| `SessionStatusEnum` | `ACTIVE`、`INACTIVE`、`ENDED`、`ARCHIVED` |
| `TranslationTypeEnum` | `STANDARD`、`PROFESSIONAL`、`FAST`、`ACCURATE` |
| `DocumentTypeEnum` | `PDF`、`DOC`、`DOCX`、`TXT`、`XLS`、`XLSX`、`PPT`、`PPTX`、`HTML`、`XML`、`JSON` |
| `MessageTypeEnum` | `TEXT(1)`、`IMAGE(2)`、`FILE(3)`、`VOICE(4)`、`SYSTEM(5)` |
| `AgentTaskStatusEnum` | `RUNNING`、`COMPLETED`、`FAILED` |
| `AgentStepTypeEnum` | `PLAN`、`TOOL_CALL`、`TOOL_RESULT`、`FINAL`、`ERROR` |
| `AgentStepStatusEnum` | `SUCCESS`、`FAILED` |

---

## 12. AI 智能体接口 `/api/agent`（新增）

需登录（`/api/agent/**` 自动受 `AuthTokenInterceptor` 保护）；JSON 响应由 `ApiResponseAdvice` 统一包装（SSE 不包装）。

### 12.1 提交并同步执行任务

`POST /api/agent/tasks`

请求体（`AgentTaskRequest`）：

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `message` | string | 是 | 自然语言指令，非空且 ≤ 4000 字符 |
| `sessionId` | string | 否 | 会话 ID（≤64 字符），不传则生成 UUID；同会话多轮任务共享历史窗口 |
| `sourceLanguage` | string | 否 | 源语言提示（规则降级时作为 `sourceLanguage`，默认 `auto`） |
| `targetLanguage` | string | 否 | 目标语言提示（无语言关键词时作为目标语言推断） |

响应 `data`（`AgentTaskResponse`）：`id`、`sessionId`、`title`、`prompt`、`status`（`COMPLETED`/`FAILED`）、`planSummary`、`finalAnswer`、`stepsCount`、`usedTools`（逗号分隔）、`model`、`fallback`、`totalTokens`、`durationMs`、`errorMessage`、`createdAt`、`completedAt`、`steps[]`。

`steps[]`（`AgentStepResponse`）：`id`、`stepOrder`、`stepType`（`PLAN`/`TOOL_CALL`/`TOOL_RESULT`/`FINAL`/`ERROR`）、`toolName`、`toolInput`（JSON 字符串）、`toolOutput`（JSON 字符串，截断）、`content`、`status`（`SUCCESS`/`FAILED`）、`durationMs`、`createdAt`。

示例请求：

```json
{ "message": "把“人工智能正在改变世界”翻译成英文并评估质量", "sessionId": "web-demo-001" }
```

未配置 `DASHSCOPE_API_KEY` 时走规则降级：`fallback=true`，`errorMessage="DashScope API Key 未配置，已使用规则降级"`，`usedTools="translate_text,assess_quality"`，`finalAnswer` 包含 `【译文】` 与 `【质量评估】`（评分/维度/建议/注意事项）；步骤典型为 2 个 PLAN（降级说明 + 规则规划）+ 2 组 TOOL_CALL/TOOL_RESULT + FINAL，共 7 步。配置 Key 后由模型自主规划工具调用。

### 12.2 任务历史（分页）

`GET /api/agent/tasks?page=0&size=10`

- 仅返回当前登录用户任务，按创建时间倒序；`size` 上限 50；
- 响应 `data` 为 Spring `Page<AgentTaskSummaryResponse>`：`content[]` 摘要字段 `id/sessionId/title/prompt/status/finalAnswer(截断120字符)/stepsCount/usedTools/model/fallback/durationMs/createdAt/completedAt`，以及 `totalElements`、`totalPages` 等。

### 12.3 任务详情

`GET /api/agent/tasks/{id}`

- 仅任务所有者可查；不存在或非本人返回 HTTP 400，`{ "success": false, "message": "非法参数", "error": "ILLEGAL_ARGUMENT", "data": "任务不存在" }`；
- 响应 `data` 为 `AgentTaskResponse`（包含全部 `steps`，按 `stepOrder` 升序）。

### 12.4 可用工具清单

`GET /api/agent/tools`

响应 `data`：`AgentToolInfo[]`（`name`、`description`、`parameters` 即 JSON Schema）。当前 7 个工具：`add_terminology`、`assess_quality`、`detect_language`、`get_points`、`polish_text`、`search_terminology`、`translate_text`（实际顺序由 Spring Bean 注入顺序决定）。

### 12.5 SSE 流式执行

`GET /api/agent/stream?message=<必填>&sessionId=&sourceLanguage=&targetLanguage=`

- 响应 `Content-Type: text/event-stream`，超时 120 秒；任务在 `chatSseExecutor` 线程池异步执行；事件 `data` 均为 JSON 字符串并附带 `taskId`：

| 事件 | data 示例 | 触发时机 |
| --- | --- | --- |
| `plan` | `{"summary":"规则降级规划：翻译 + 质量评估","taskId":12}` | 规划步骤产生时 |
| `tool_call` | `{"tool":"translate_text","input":"{...}","taskId":12}` | 调用工具前 |
| `tool_result` | `{"tool":"translate_text","output":"{...}","success":true,"durationMs":66,"taskId":12}` | 工具执行后 |
| `final` | `{"answer":"【译文】...","taskId":12}` | 任务成功结束 |
| `error` | `{"message":"SSE 连接超时","taskId":12}` | 执行异常 / 超时 |

本地实测无 Key 时事件顺序：`plan, plan, tool_call, tool_result, tool_call, tool_result, final`。

### 12.6 配置项与错误说明

- `app.agent.max-steps`（默认 6）：超过最大步数任务 `FAILED`，`errorMessage` 含“超过最大推理步数”；
- `app.agent.timeout-seconds`（默认 60）：单次 LLM 请求超时；超时或 4xx/5xx 触发降级（无观察结果时）或基于已有结果汇总；
- `app.agent.history-window`（默认 10）、`app.agent.max-tool-result-chars`（默认 4000）；
- 单工具异常/非法参数 JSON 不会使接口失败：对应步骤 `status=FAILED`，错误 JSON 回填模型继续推理；未登录 401 由拦截器返回 `{"code":401,"message":"..."}`。

---

## 13. 用户资料与密码 `/api/user`（需登录）

> 通过 `AuthTokenInterceptor` 校验登录态（`Authorization: Bearer <token>` 或 Cookie `auth_token`），`UserContext` 提供当前用户 ID。以下接口返回统一 `ApiResponse`。

### 13.1 获取当前用户资料

`GET /api/user/profile`

响应 `data`：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` / `username` / `email` / `phone` / `nickname` | string / number | 当前账号在数据库中的真实资料 |
| `avatarUrl` | string | 头像 URL（可为空） |
| `role` / `status` | string | 角色（`USER` / `ADMIN`）与状态（`ACTIVE` 等） |
| `createdAt` / `lastLoginTime` | string | 注册时间 / 最后登录时间（LocalDateTime） |
| `membershipActive` | boolean | 当前是否有未到期的会员 |
| `membership` | object \| null | 最近一条会员记录：`type`（`MONTHLY`/`QUARTERLY`/`YEARLY`）、`status`、`startAt`、`endAt`、`periodQuota`、`periodUsed`、`active` |

### 13.2 更新当前用户资料

`PUT /api/user/profile`

请求体：`{ "nickname": "云端演示用户", "email": "user@example.com" }`

- `nickname` 非空且 ≤ 100 字符；`email` 需符合邮箱格式（≤ 100 字符）且未被其他账号占用；`username`、`phone` 不可通过该接口修改。
- 校验失败返回 HTTP 400（`success=false`，`message` 说明原因）；成功返回 `data` 为更新后的资料（结构同 13.1）。

### 13.3 修改密码

`PUT /api/user/password`

请求体：`{ "oldPassword": "旧密码", "newPassword": "新密码" }`

- 校验当前密码（`PasswordUtils.verifyPassword`），新密码长度 6~64 位；当前密码错误、长度不合法或为空返回 HTTP 400 与 `message`。
- 成功后新密码使用随机盐 SHA-256 迭代哈希存储；成功响应 `message="密码修改成功"`、`data="ok"`。

---

## 14. 个人统计 `/api/statistics`（需登录）

### 14.1 当前用户统计概览

`GET /api/statistics/overview`

按当前登录用户统计真实数据（数据库聚合），响应 `data`：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `userId` | number | 当前用户 ID |
| `translations` | number | 文本翻译记录总数（`translation_records`） |
| `documents` | number | 文档翻译任务总数（`document_translations`） |
| `characters` | number | 翻译字符总数（文本记录 + 已完成文档任务的字符数之和） |
| `terms` | number | 当前用户术语条目数 |
| `pointsBalance` | number | 当前点数余额 |
| `avgQuality` | number \| null | 文本翻译记录的平均质量分 |
| `languagePairs` | array | 最多 6 项热门语言对：`{sourceLanguage, targetLanguage, pair(中文名), count, percent}`，按次数降序，合并文本与文档记录 |
| `engines` | array | 文本翻译引擎分布：`{engine, label, count, percent}`（`QWEN` / `ALIBABA_CLOUD`，历史数据中的其他引擎原样显示） |
| `generatedAt` | string | 统计生成时间 |

> 说明：`/api/membership/plans`（会员套餐定价）为公开接口，无需登录；`/quality` 页面路由会重定向到首页的真实质量评估标签页 `/#quality-assessment`；`/api/user/**` 与 `/api/statistics/**` 均未被拦截器放行，未登录访问返回 401。
