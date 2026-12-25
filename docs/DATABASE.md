# 数据库设计说明

- **数据库**：MySQL 8.0+，库名 `translation`，字符集 `utf8mb4`，排序规则 `utf8mb4_unicode_ci`
- **ORM**：Spring Data JPA / Hibernate（`spring.jpa.hibernate.ddl-auto: update`）
- **脚本目录**：`database/`

| 脚本 | 作用 |
| --- | --- |
| `01_create_tables.sql` | 建表脚本：22 张核心表（含 12 个约束/外键定义）；已修正 `user_id` 列与实体 `Long` 类型不一致（`points_accounts`/`points_transactions`/`user_memberships`/`membership_orders`/`translation_records`/`terminology_entries`/`usage_statistics`），全新 MySQL 8 可一次执行成功 |
| `02_init_data.sql` | 初始化数据：支持语言、术语分类、翻译引擎、系统配置、示例术语、演示用户、系统通知、示例翻译记录/质量评估/统计数据；示例记录/统计的 `user_id` 改为数值（2/3），并在末尾补 `UPDATE terminology_entries SET user_id=1 WHERE user_id IS NULL` 以对齐实体 |
| `03_create_indexes.sql` | 索引优化与 4 个统计视图（`v_user_translation_stats`、`v_terminology_usage_stats`、`v_translation_quality_stats`、`v_system_performance_stats`） |
| `04_agent_tables.sql` | **新增** AI Agent 两张表：`agent_tasks`、`agent_steps`（含索引与级联外键 `fk_agent_steps_task_id`） |
| `PROJECT_SUMMARY.md` | 数据库设计项目总结（设计思路、部署与维护建议） |

> `database/translation_init_2025-12-01.sql` 是包含真实用户数据的本地导出（用户、对话、翻译记录等），**已通过 `.gitignore` 排除，不随仓库发布**。

初始化顺序：

```bash
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS translation DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
mysql -u root -p translation < database/01_create_tables.sql
mysql -u root -p translation < database/02_init_data.sql
mysql -u root -p translation < database/03_create_indexes.sql
mysql -u root -p translation < database/04_agent_tables.sql
```

> 应用启动时 `ddl-auto: update` 会根据实体类自动补齐缺失的表和字段（例如 `Moment` 实体对应的 `moments` 表）。在 MySQL 8.0.35 上顺序执行上述 4 个脚本后共 **25 张基础表 + 4 个视图**（22 张脚本表 + `moments` + `agent_tasks` + `agent_steps`），启动 `prod` profile 无 DDL 告警。

---

## 1. 表清单（按业务域）

### 1.1 用户与设置

| 表 | 对应实体 | 说明 |
| --- | --- | --- |
| `users` | `User` | 用户账号：用户名、邮箱、`password_hash`、昵称、手机号、头像、语言偏好、时区、角色（`USER`/`ADMIN`/`SUPER_ADMIN` 等）、状态（`ACTIVE`/`INACTIVE`/`SUSPENDED`）、最后登录时间与 IP |
| `user_settings` | `UserSetting` | 用户偏好键值对（默认语言、自动翻译、术语库开关、主题、字号等），外键 `user_id → users.id`（级联删除） |

### 1.2 翻译记录与对话

| 表 | 对应实体 | 说明 |
| --- | --- | --- |
| `translation_records` | `TranslationRecord` | 文本/对话翻译记录：`user_id`（支持匿名）、源/目标语言、原文、译文、翻译类型、引擎、状态、质量分、字符数、耗时、点数等 |
| `chat_sessions` | `ChatSession` | 对话翻译会话：`session_id` 唯一标识、双方语言、标题、状态（`ACTIVE`/`INACTIVE`/`ENDED`/`ARCHIVED`）、参与者与消息计数、未读数 |
| `chat_messages` | `ChatMessage` | 会话消息：外键 `session_id → chat_sessions.id`（级联删除）、发送者、原文、译文、语言对、消息类型（`TEXT`/`IMAGE`/`FILE`/`VOICE`/`SYSTEM`）、翻译状态、是否使用术语库、消息序号、已读状态等 |

### 1.3 文档与文件存储

| 表 | 对应实体 | 说明 |
| --- | --- | --- |
| `document_translations` | `DocumentTranslation` | 文档翻译任务：原文件名、大小、类型、源/目标语言、状态（`PENDING`/`UPLOADING`/`PROCESSING`/`COMPLETED`/`FAILED`/`CANCELLED`，应用层另有 `PAUSED` 状态）、进度、原文件/译文对象路径、引擎、是否使用术语库、质量分、耗时、错误信息、译文内容等 |
| `file_storage` | `FileStorage` | 对象存储元数据：文件名、原始名、MinIO 路径、大小、MIME、存储类型（`MINIO` 等）、是否公开、用户 ID |

### 1.4 术语库

| 表 | 对应实体 | 说明 |
| --- | --- | --- |
| `terminology_entries` | `TerminologyEntry` | 术语条目：源/目标术语、语言对、分类（`TECHNOLOGY`/`BUSINESS`/`MEDICAL`/`LEGAL`/`FINANCE`/`EDUCATION`/`SCIENCE`/`GENERAL`）、领域、定义/备注、使用次数、是否启用、`created_by`/`user_id` |
| `terminology_categories` | —（由脚本创建） | 术语分类字典：分类名称、编码、描述、排序、是否启用 |

### 1.5 质量评估

| 表 | 对应实体 | 说明 |
| --- | --- | --- |
| `quality_assessments` | `QualityAssessment` | 译文质量评估：外键 `translation_record_id → translation_records.id`（级联删除）、整体/准确性/流畅性/一致性/完整性评分、改进建议、注意事项、优点、评估详情 JSON、评估耗时、评估引擎、是否人工评估、评估人 ID |

### 1.6 系统配置与元数据

| 表 | 对应实体 | 说明 |
| --- | --- | --- |
| `system_configs` | `SystemConfig` | 系统参数键值对：配置键、值、类型、描述、分类、是否启用 |
| `translation_engines` | `TranslationEngine` | 翻译引擎配置：名称、编码、配置 JSON、是否默认/启用、支持语言列表、优先级、限流配置 |
| `supported_languages` | `SupportedLanguage` | 支持语言字典：语言代码、中英文名称、本地名称、是否启用、排序、使用统计 |

### 1.7 统计与审计

| 表 | 对应实体 | 说明 |
| --- | --- | --- |
| `usage_statistics` | `UsageStatistics` | 用户每日使用统计：日期、翻译次数、字符数、文档数、聊天消息数、API 调用次数等 |
| `operation_logs` | `OperationLog` | 操作日志：用户、操作类型、操作对象、描述、IP、User-Agent、请求参数、结果与耗时 |

### 1.8 通知

| 表 | 对应实体 | 说明 |
| --- | --- | --- |
| `system_notifications` | `SystemNotification` | 系统公告：标题、内容、类型、优先级、是否发布、发布时间、过期时间、目标用户组 |
| `user_notifications` | `UserNotification` | 用户通知：外键 `notification_id → system_notifications.id`（级联删除）、用户 ID、已读状态与时间 |

### 1.9 点数、会员与支付

| 表 | 对应实体 | 说明 |
| --- | --- | --- |
| `points_accounts` | `PointsAccount` | 用户点数账户：`user_id`（唯一）、余额、创建/更新时间 |
| `points_transactions` | `PointsTransaction` | 点数流水：用户 ID、交易类型（`DEDUCT`/`ADD`/`BONUS`/`REFUND`/`ADJUST`）、数量、描述、关联业务 ID、创建时间 |
| `user_memberships` | `UserMembership` | 会员订阅：用户 ID、类型（`MONTHLY`/`QUARTERLY`/`YEARLY`）、状态（`ACTIVE`/`EXPIRED`/`CANCELLED`）、起止时间、周期配额与已用配额 |
| `membership_orders` | `MembershipOrder` | 会员订单：订单号 `order_no`（唯一）、用户 ID、会员类型、月数、金额、币种、状态（`PENDING`/`PAID`/`CANCELLED`/`REFUNDED`）、周期配额、支付统计（`payment_count`、`latest_payment_id`）、支付时间与会员起止时间 |
| `payment_records` | `PaymentRecord` | 支付记录：支付单号 `payment_no`、订单 ID、第三方交易号、渠道（`provider`）与方式（`method`）、金额、币种、状态（`INITIATED`/`SUCCESS`/`FAILED`/`REFUNDED`/`CANCELLED`）、支付时间 |

### 1.10 社区动态

| 表 | 对应实体 | 说明 |
| --- | --- | --- |
| `moments` | `Moment` | 动态内容（`/moments` 页面数据）；不在 `01_create_tables.sql` 中，由 JPA `ddl-auto: update` 在启动时创建 |

### 1.11 AI Agent（新增）

| 表 | 对应实体 | 说明 |
| --- | --- | --- |
| `agent_tasks` | `AgentTask` | Agent 任务：`session_id`（多轮会话分组）、`user_id`、`title`、`prompt`、`status`（`RUNNING`/`COMPLETED`/`FAILED`）、`plan_summary`、`final_answer`、`steps_count`、`used_tools`（逗号串）、`model`、`fallback`、`total_tokens`、`duration_ms`、`error_message`、`created_at`、`completed_at`；索引 `idx_agent_tasks_user_created(user_id, created_at)`、`idx_agent_tasks_session(user_id, session_id)` |
| `agent_steps` | `AgentStep` | Agent 执行步骤：外键 `task_id → agent_tasks.id ON DELETE CASCADE`、`step_order`、`step_type`（`PLAN`/`TOOL_CALL`/`TOOL_RESULT`/`FINAL`/`ERROR`）、`tool_name`、`tool_input`、`tool_output`（JSON，截断）、`content`、`status`（`SUCCESS`/`FAILED`）、`duration_ms`、`created_at`；索引 `idx_agent_steps_task_order(task_id, step_order)` |

> `agent_tasks` / `agent_steps` 与 `users.id` 为逻辑关联（`user_id`，应用层用 `findByIdAndUserId` 校验归属）；表结构详见 `database/04_agent_tables.sql`。

---

## 2. 核心关系

```mermaid
erDiagram
    users ||--o{ user_settings : "user_id"
    users ||--o{ user_notifications : "user_id"
    system_notifications ||--o{ user_notifications : "notification_id"
    chat_sessions ||--o{ chat_messages : "session_id"
    translation_records ||--o{ quality_assessments : "translation_record_id"
    users ||--o{ user_memberships : "user_id"
    users ||--o{ membership_orders : "user_id"
    membership_orders ||--o{ payment_records : "order_id"
    users ||--|| points_accounts : "user_id"
    users ||--o{ points_transactions : "user_id"
    users ||--o{ translation_records : "user_id (逻辑关联, 可为空)"
    users ||--o{ document_translations : "user_id (逻辑关联)"
    users ||--o{ terminology_entries : "user_id / created_by (逻辑关联)"
```

- **物理外键**（脚本中显式声明）：`user_settings.user_id → users.id`、`chat_messages.session_id → chat_sessions.id`、`quality_assessments.translation_record_id → translation_records.id`、`user_notifications.notification_id → system_notifications.id` 等，均为 `ON DELETE CASCADE`。
- **逻辑关联**（由应用层维护）：`translation_records.user_id`、`document_translations.user_id`、`terminology_entries.user_id/created_by`、`points_transactions.user_id`、`user_memberships.user_id`、`membership_orders.user_id`、`payment_records.order_id`、`operation_logs.user_id`、`usage_statistics.user_id`。
- **类型说明**：早期脚本中部分 `user_id` 字段为 `varchar(100)`（兼容匿名），新增的点数/会员表使用 `varchar(64)` 或 `bigint`；JPA 以实体字段类型为准，启动时由 `ddl-auto: update` 保证一致。

---

## 3. 初始化数据说明（`02_init_data.sql`）

| 序号 | 内容 |
| --- | --- |
| 1 | 支持语言（50+ 种语言的代码、中英文名、本地名） |
| 2 | 术语库分类（技术、商务、医疗、法律、金融、教育、科学、通用等） |
| 3 | 翻译引擎配置（阿里云、通义千问等） |
| 4 | 系统配置（默认引擎、缓存、质量评估阈值等） |
| 5 | 示例术语（人工智能、机器学习、投资、流动性等） |
| 6 | 演示用户（`admin`、`demo_user`、`test_user`，密码字段为示例哈希，未绑定手机号） |
| 7 | 演示用户配置（默认语言、主题等） |
| 8 | 系统公告（欢迎使用智能翻译助手等） |
| 9 | 示例翻译记录 |
| 10 | 示例质量评估 |
| 11 | 示例使用统计 |

> 应用登录采用手机号注册（`/api/auth/register/phone`），`02_init_data.sql` 中的演示用户仅用于初始化演示数据，无法直接通过手机号登录；请通过登录页注册新账号使用。

---

## 4. 索引与视图（`03_create_indexes.sql`）

- 为 `users`、`translation_records`、`document_translations`、`terminology_entries` 等表补充复合索引、唯一索引、全文索引，以及点数/会员相关索引（如 `idx_points_transactions_user_created`、`idx_user_memberships_user_status`）。
- 创建 4 个统计视图：
  - `v_user_translation_stats`：用户维度翻译统计
  - `v_terminology_usage_stats`：术语使用统计
  - `v_translation_quality_stats`：翻译质量统计
  - `v_system_performance_stats`：系统性能统计

索引与视图的详细定义见 `database/03_create_indexes.sql`，设计背景与维护建议见 `database/PROJECT_SUMMARY.md`。

---

## 5. 数据维护建议

- **备份**：每日 `mysqldump --single-transaction --routines --triggers translation`，保留 7–30 天；重要变更前手动快照。
- **表结构变更**：生产环境将 `ddl-auto` 调整为 `validate` 后，所有变更以 SQL 迁移脚本方式执行并纳入版本管理。
- **敏感数据**：`users.password_hash` 为加盐哈希；导出数据（如本地 `translation_init_*.sql`）包含手机号、翻译内容与对话记录，禁止公开分享。
- **归档清理**：可定期按 `created_at` 归档 `translation_records`、`chat_messages`、`operation_logs`、`usage_statistics` 等增长较快的表；`DocumentTranslationService.cleanupExpiredTranslations(daysToKeep)` 可用于清理过期文档任务。
