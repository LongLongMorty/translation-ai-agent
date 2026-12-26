# 配置说明

应用的配置文件为 `src/main/resources/application.yml`。仓库内**不包含任何真实密钥**，敏感配置全部支持通过环境变量覆盖，本地开发可以使用被 `.gitignore` 忽略的 `application-local.yml` 或 `.env` 文件。

> 约定：`${ENV_NAME:default}` 表示优先读取环境变量 `ENV_NAME`，未设置时使用 `default`。

---

## 1. 环境变量总览

### 1.1 基础服务

| 环境变量 | 默认值 | 说明 |
| --- | --- | --- |
| `DB_URL` | `jdbc:mysql://localhost:3306/translation?useUnicode=true&characterEncoding=utf8&serverTimezone=UTC&useSSL=false&allowPublicKeyRetrieval=true` | MySQL 连接串 |
| `DB_USERNAME` | `root` | MySQL 用户名 |
| `DB_PASSWORD` | `123456` | MySQL 密码（本地开发默认值，**生产必须修改**） |
| `REDIS_HOST` | `localhost` | Redis 主机 |
| `REDIS_PORT` | `6379` | Redis 端口 |
| `REDIS_PASSWORD` | 空 | Redis 密码（无密码留空） |
| `REDIS_DATABASE` | `2` | Redis 数据库索引 |
| `MINIO_ENDPOINT` | `http://localhost:9000` | MinIO 服务地址 |
| `MINIO_ACCESS_KEY` | `minioadmin` | MinIO Access Key |
| `MINIO_SECRET_KEY` | `minioadmin` | MinIO Secret Key |
| `MINIO_BUCKET` | `translation-dev` | 存储桶名称（启动时不存在会自动创建） |
| `MINIO_SECURE` | `false` | 是否使用 HTTPS 访问 MinIO |
| `APP_BASE_URL` | `http://localhost:7002` | 对外访问基础地址（用于扫码支付 Mock 收银台链接；建议直接设置该环境变量；同时作为 `app.baseUrl` 默认值） |
| `ROCKETMQ_NAME_SERVER` | `127.0.0.1:9876` | RocketMQ NameServer 地址 |
| `APP_MQ_ENABLED` | `false` | 是否启用订单超时取消的 RocketMQ 监听器 |

### 1.2 AI 服务

| 环境变量 | 默认值 | 说明 |
| --- | --- | --- |
| `DASHSCOPE_API_KEY` | 空 | 大模型 API Key；用于 Agent 规划/工具调用、`QWEN` 引擎、语言检测、译后润色、质量评估、客服回复 |
| `DASHSCOPE_BASE_URL` | `https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions` | OpenAI 兼容 Chat Completions 完整地址（需含 `/chat/completions`）；可指向百炼 MaaS 等兼容端点 |
| `DASHSCOPE_MODEL` | `qwen3-max` | **在线翻译（`QWEN` 引擎）**、语言检测、润色、质量评估、客服回复等普通 LLM 能力使用的模型（如 `qwen-plus`，云端实测 `deepseek-v4.1-flash-1017`） |
| `DASHSCOPE_AGENT_MODEL` | 空（复用 `DASHSCOPE_MODEL`） | **AI Agent 编排（规划 / 工具决策 / 最终答复）专用模型**（如 `deepseek-v4.1-flash-1214`）；留空时与 `DASHSCOPE_MODEL` 相同 |
| `ALIYUN_ACCESS_KEY_ID` | `your-access-key-id` | 阿里云 AccessKey ID；用于 `ALIBABA_CLOUD` 机器翻译 |
| `ALIYUN_ACCESS_KEY_SECRET` | `your-access-key-secret` | 阿里云 AccessKey Secret |

> 说明：`AliyunTranslationConfig` 在启动时要求 `ai.aliyun.access-key-id` 与 `access-key-secret` 非空，因此配置文件中保留了非空占位默认值以保证项目可直接启动；未替换为真实密钥时，阿里云翻译调用会失败并进入降级逻辑。
>
> `ai.dashscope.enabled` 仅作为配置声明保留，当前代码通过 API Key 是否为空判断可用性。

### 1.3 认证

| 环境变量 | 默认值 | 说明 |
| --- | --- | --- |
| `JWT_SECRET` | 本地开发默认密钥 | JWT HS256 签名密钥，**至少 32 字节**；`JwtUtil` 依次读取环境变量 `JWT_SECRET`、JVM 参数 `-Djwt.secret`、默认值 |

### 1.4 支付

| 环境变量 | 默认值 | 说明 |
| --- | --- | --- |
| `PAY_ALIPAY_SANDBOX` | `true` | 支付宝是否使用沙箱网关 |
| `PAY_ALIPAY_APP_ID` | 空 | 支付宝应用 ID |
| `PAY_ALIPAY_PRIVATE_KEY` | 空 | 商户私钥 |
| `PAY_ALIPAY_PUBLIC_KEY` | 空 | 支付宝公钥 |
| `PAY_ALIPAY_NOTIFY_URL` | `http://localhost:${server.port}/api/payment/notify/alipay` | 支付宝异步通知地址 |
| `PAY_WECHAT_APP_ID` | 空 | 微信支付 AppID |
| `PAY_WECHAT_MCHID` | 空 | 微信支付商户号 |
| `PAY_WECHAT_SERIAL_NO` | 空 | 商户证书序列号 |
| `PAY_WECHAT_API_V3_KEY` | 空 | API v3 密钥 |
| `PAY_WECHAT_PRIVATE_KEY_PATH` | 空 | 商户私钥文件路径（本地文件绝对/相对路径） |
| `PAY_WECHAT_NOTIFY_URL` | `http://localhost:${server.port}/api/payment/notify/wechat` | 微信支付异步通知地址 |

> 支付配置不完整时不会创建真实的支付 SDK Bean，预下单会自动降级为本地 Mock 收银台页面。请勿把私钥文件（`*.pem`、`*.p12`、`*.key`）提交到仓库，`.gitignore` 已做排除。

---

## 2. application.yml 配置项

### 2.1 服务与 Web

| 配置项 | 当前值 | 说明 |
| --- | --- | --- |
| `server.port` | `7002` | HTTP 端口 |
| `server.servlet.context-path` | `/` | 上下文路径 |
| `spring.application.name` | `translation-ai-agent` | 应用名 |
| `spring.thymeleaf.cache` | `false` | 开发期关闭模板缓存（生产建议 `true`） |
| `spring.thymeleaf.encoding` / `mode` / `prefix` / `suffix` | `UTF-8` / `HTML` / `classpath:/templates/` / `.html` | 模板配置 |
| `spring.websocket.allowed-origins` | `*` | 声明项；STOMP 端点实际在 `WebSocketConfig` 中设置 `setAllowedOriginPatterns("*")` |
| `spring.servlet.multipart.max-file-size` | `50MB` | 单文件上传上限 |
| `spring.servlet.multipart.max-request-size` | `100MB` | 单次请求上限 |
| `app.baseUrl` / `app.base-url` | `${APP_BASE_URL:http://localhost:7002}` | 对外基础地址（支付 Mock 收银台链接取自 `app.base-url`，未设置时回退 `app.baseUrl`，均为空时默认 `http://localhost:7002`） |

### 2.2 数据源与 JPA

| 配置项 | 当前值 | 说明 |
| --- | --- | --- |
| `spring.datasource.url` | `${DB_URL:...}` | MySQL 连接串 |
| `spring.datasource.driver-class-name` | `com.mysql.cj.jdbc.Driver` | 驱动 |
| `spring.datasource.username` / `password` | `${DB_USERNAME:root}` / `${DB_PASSWORD:123456}` | 数据库账号 |
| `spring.jpa.hibernate.ddl-auto` | `update` | 启动时自动更新表结构（生产建议改为 `validate` 或 `none`） |
| `spring.jpa.show-sql` | `true` | 打印 SQL（生产建议关闭） |
| `spring.jpa.properties.hibernate.format_sql` | `true` | 格式化 SQL |
| `spring.jpa.properties.hibernate.dialect` | `org.hibernate.dialect.MySQLDialect` | 方言 |

### 2.3 Redis 与 Elasticsearch

| 配置项 | 当前值 | 说明 |
| --- | --- | --- |
| `spring.data.redis.database` | `${REDIS_DATABASE:2}` | Redis DB |
| `spring.data.redis.host` | `${REDIS_HOST:localhost}` | 主机 |
| `spring.data.redis.port` | `${REDIS_PORT:6379}` | 端口 |
| `spring.data.redis.password` | `${REDIS_PASSWORD:}` | 密码 |
| `spring.data.redis.timeout` | `10000ms` | 命令超时 |
| `spring.data.redis.lettuce.pool.*` | `max-active: 20`、`max-idle: 10`、`min-idle: 5`、`max-wait: 5000ms` | Lettuce 连接池参数 |
| `spring.elasticsearch.*` | `uris: http://localhost:9200` | 声明项，当前未引入 Elasticsearch 依赖，不参与运行 |

> `RedisConfig` 使用 `spring.data.redis.*`（兼容 `spring.redis.*`）手动构建 `LettuceConnectionFactory`（单机模式）。Redis 当前主要承载登录会话 `auth:token:{token}`。

### 2.4 AI 服务

| 配置项 | 当前值 | 说明 |
| --- | --- | --- |
| `ai.dashscope.enabled` | `true` | 声明项 |
| `ai.dashscope.api-key` | `${DASHSCOPE_API_KEY:}` | 大模型 API Key（默认 DashScope） |
| `ai.dashscope.chat.options.model` | `${DASHSCOPE_MODEL:qwen3-max}` | 在线翻译 / 语言检测 / 润色 / 质量评估 / 客服回复等普通 LLM 能力使用的模型（优先于顶层 `model`） |
| `ai.dashscope.agent-model` | `${DASHSCOPE_AGENT_MODEL:}` | **Agent 编排专用模型**（`DashscopeChatClient` 与 Agent 任务记录的 `model` 字段）；为空时回退到 `chat.options.model` |
| `ai.dashscope.base-url` | `${DASHSCOPE_BASE_URL:https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions}` | OpenAI 兼容 Chat Completions 完整地址（需包含 `/chat/completions`；支持切换到其他兼容端点，需模型支持 tools/function calling） |
| `ai.dashscope.model`（代码默认） | `qwen-plus` | 未配置 `chat.options.model` 时的回退模型 |
| `ai.dashscope.temperature`（代码默认） | `0.2` | 采样温度 |
| `ai.aliyun.access-key-id` | `${ALIYUN_ACCESS_KEY_ID:your-access-key-id}` | 阿里云 AK |
| `ai.aliyun.access-key-secret` | `${ALIYUN_ACCESS_KEY_SECRET:your-access-key-secret}` | 阿里云 SK |
| `ai.aliyun.region` | `cn-hangzhou` | 区域 |
| `ai.aliyun.endpoint` | `mt.cn-hangzhou.aliyuncs.com` | 机器翻译端点 |

### 2.5 MinIO / S3 兼容对象存储

> 应用通过 MinIO Java SDK 访问 S3 API；`docker-compose.yml` 中的 `minio` 服务使用 `rustfs/rustfs:latest`（MinIO 官方 Docker Hub 镜像已下架），环境变量仍沿用 `MINIO_*` 命名，应用无感。Compose 中 RustFS 控制台端口 9001，默认账号来自 `MINIO_ACCESS_KEY/MINIO_SECRET_KEY`。

| 配置项 | 当前值 | 说明 |
| --- | --- | --- |
| `minio.endpoint` | `${MINIO_ENDPOINT:http://localhost:9000}` | 服务地址 |
| `minio.bucketName` | `${MINIO_BUCKET:translation-dev}` | 存储桶 |
| `minio.secure` | `${MINIO_SECURE:false}` | 是否 HTTPS |
| `minio.accessKey` | `${MINIO_ACCESS_KEY:minioadmin}` | Access Key |
| `minio.secretKey` | `${MINIO_SECRET_KEY:minioadmin}` | Secret Key |

对象命名规则：原文件 `original/{uuid}-{原始文件名}`，译文 `translated/{uuid}-{目标语言}.{ext}`。

### 2.6 应用业务配置

| 配置项 | 当前值 | 说明 |
| --- | --- | --- |
| `app.translation.supported-languages` | `zh`、`en`、`ja`、`ko`、`fr`、`de`、`es`、`ru` | 声明项；接口实际返回 `TranslationServiceImpl.SUPPORTED_LANGUAGES`（额外包含 `ar`、`pt`） |
| `app.translation.quality.*` | `enabled: true`、`threshold: 0.8`、`dimensions: [...]` | 声明项 |
| `app.translation.cache.*` | `enabled: true`、`ttl: 3600`、`max-size: 10000` | 声明项（翻译结果缓存当前为空实现） |
| `app.document.supported-formats` | `pdf`、`doc`、`docx`、`xls`、`xlsx`、`ppt`、`pptx`、`txt` | 声明项；实际上传校验以 `DocumentTranslationServiceImpl` 内置列表为准（一致） |
| `app.document.max-size` / `timeout` | `50` / `300` | 声明项 |
| `app.mq.enabled` | `${APP_MQ_ENABLED:false}` | 是否启用 `OrderCancelListener`（RocketMQ 延迟取消订单） |
| `app.membership.monthly-quota` | `5000` | 会员每月配额 |
| `app.membership.subscribe-bonus-points` | `5000` | 会员开通赠送点数（仅订单首笔成功支付触发赠送） |
| `app.points.text-deduction` | `1` | 文本翻译每次扣点（未命中缓存且存在 `userId` 时） |
| `app.points.document-deduction` | `10` | 文档翻译任务启动扣点 |
| `app.agent.max-steps` | `6` | AI Agent 单任务最大推理步数（含模型规划与工具调用轮次），超过则任务 FAILED |
| `app.agent.timeout-seconds` | `60` | Agent 单次 LLM 请求超时（秒） |
| `app.agent.history-window` | `10` | 多轮记忆：同用户同 `sessionId` 加载最近已完成任务条数 |
| `app.agent.max-tool-result-chars` | `4000` | 工具入参/出参落库与回填模型的最大字符数（超出截断） |

### 2.7 RocketMQ

| 配置项 | 当前值 | 说明 |
| --- | --- | --- |
| `rocketmq.name-server` | `${ROCKETMQ_NAME_SERVER:127.0.0.1:9876}` | NameServer 地址 |
| `rocketmq.producer.group` | `translation-ai-agent-producer` | 生产者组 |
| Topic（代码常量） | `membership-order-cancel` | 订单取消延迟消息 Topic（延迟级别 16 = 30 分钟） |
| 消费组（代码常量） | `membership-order-cancel-group` | 订单取消监听消费组，仅 `app.mq.enabled=true` 时生效 |

### 2.8 支付

| 配置项 | 当前值 | 说明 |
| --- | --- | --- |
| `pay.alipay.enabled` | `true` | 启用支付宝 EasySDK 配置 |
| `pay.alipay.sandbox` | `${PAY_ALIPAY_SANDBOX:true}` | 是否沙箱网关 |
| `pay.alipay.app-id` / `merchant-private-key` / `alipay-public-key` | 空 | 支付宝应用配置 |
| `pay.alipay.notify-url` | `${PAY_ALIPAY_NOTIFY_URL:http://localhost:${server.port}/api/payment/notify/alipay}` | 异步通知地址（当前未见对应回调控制器实现） |
| `pay.wechat.enabled` | `true` | 启用微信支付配置（参数齐全时才创建 `NativePayService`） |
| `pay.wechat.app-id` / `mchid` / `merchant-serial-number` / `api-v3-key` / `private-key-path` | 空 | 微信支付参数 |
| `pay.wechat.notify-url` | `${PAY_WECHAT_NOTIFY_URL:http://localhost:${server.port}/api/payment/notify/wechat}` | 异步通知地址（当前未见对应回调控制器实现） |

### 2.9 SSE 线程池

`chat.sse.executor.*`（`ChatAsyncProperties`）：

| 配置项 | 当前值 | 说明 |
| --- | --- | --- |
| `core-pool-size` | `8` | 核心线程数 |
| `max-pool-size` | `20` | 最大线程数 |
| `queue-capacity` | `500` | 有界队列容量 |
| `keep-alive-seconds` | `60` | 空闲线程保活秒数 |
| `wait-for-tasks-to-complete-on-shutdown` | `true` | 关闭时等待任务完成 |
| `await-termination-seconds` | `5` | 关闭等待最大秒数 |
| `allow-core-thread-time-out` | `false` | 是否允许核心线程超时 |
| `thread-name-prefix` | `chat-sse-` | 线程名前缀 |

拒绝策略为 `CallerRunsPolicy`。

### 2.10 日志与监控

| 配置项 | 当前值 | 说明 |
| --- | --- | --- |
| `logging.level.cn.net.hbl.ai.translation` | `DEBUG` | 业务包日志级别 |
| `logging.level.org.springframework.ai` | `DEBUG` | Spring AI 日志 |
| `logging.level.org.hibernate.SQL` 等 | `DEBUG` / `TRACE` | Hibernate SQL 与参数绑定日志（会输出敏感参数，生产建议关闭） |
| `logging.file.name` | `logs/translation-assistant.log` | 日志文件（`logs/` 已被忽略） |
| `management.endpoints.web.exposure.include` | `health,info,metrics,prometheus` | 暴露的 Actuator 端点（`pom.xml` 已引入 `spring-boot-starter-actuator` 与 `micrometer-registry-prometheus`，实测 health/metrics/prometheus 均 200） |
| `management.endpoint.health.show-details` | `always` | 基础配置展示健康详情；`application-prod.yml` 覆盖为 `never` |
| `management.metrics.export.prometheus.enabled` | `true` | Prometheus 指标导出（已引入 `micrometer-registry-prometheus`） |

### 2.11 生产 profile（`application-prod.yml`，新增）

| 配置项 | 值 | 说明 |
| --- | --- | --- |
| `spring.jpa.show-sql` / `format_sql` | `false` / `false` | 关闭 SQL 打印 |
| `spring.thymeleaf.cache` | `true` | 开启模板缓存 |
| `logging.level.root` | `INFO` | 根日志级别 |
| `logging.level.cn.net.hbl.ai.translation` | `INFO` | 业务包 INFO（`DocumentTranslationServiceImpl` 同为 INFO） |
| `logging.level.org.hibernate.*` | `WARN` | 关闭 SQL/绑定参数 DEBUG/TRACE |
| `management.endpoint.health.show-details` | `never` | 健康检查不暴露详情 |

> 通过 `--spring.profiles.active=prod` 或环境变量 `SPRING_PROFILES_ACTIVE=prod` 激活（Dockerfile/Compose 默认已激活）。

---

## 3. 本地开发配置建议

### 3.1 使用 `application-local.yml`

在 `src/main/resources/` 下新建 `application-local.yml`（已被 `.gitignore` 排除）：

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/translation?useUnicode=true&characterEncoding=utf8&serverTimezone=UTC&useSSL=false&allowPublicKeyRetrieval=true
    username: root
    password: your_local_password
  data:
    redis:
      host: localhost
      port: 6379
      database: 2
      password:

minio:
  endpoint: http://localhost:9000
  accessKey: minioadmin
  secretKey: minioadmin
  bucketName: translation-dev

ai:
  dashscope:
    api-key: sk-your-real-key
  aliyun:
    access-key-id: your-real-ak
    access-key-secret: your-real-sk
```

启动方式：

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=local
# 或
java -jar target/translation-ai-agent-1.0.0.jar --spring.profiles.active=local
```

### 3.2 最小可运行配置

| 场景 | 需要的配置 |
| --- | --- |
| 仅启动并浏览页面 | MySQL + Redis + MinIO 可用即可（其余使用默认值） |
| 使用 `QWEN` 引擎 / 润色 / 质量评估 / 客服回复 / Agent 大模型路径 | 配置 `DASHSCOPE_API_KEY`（非 DashScope 端点再配 `DASHSCOPE_BASE_URL` 完整 `/chat/completions` 地址）；`DASHSCOPE_MODEL` 控制在线翻译等普通能力模型，`DASHSCOPE_AGENT_MODEL` 控制 Agent 编排模型（留空复用前者） |
| 使用 `ALIBABA_CLOUD` 引擎 | 配置 `ALIYUN_ACCESS_KEY_ID` 与 `ALIYUN_ACCESS_KEY_SECRET` |
| 使用真实支付宝 / 微信扫码支付 | 配置对应支付参数，并设置 `APP_BASE_URL` 为可访问地址 |
| 订单 30 分钟自动取消 | 部署 RocketMQ，设置 `ROCKETMQ_NAME_SERVER` 与 `APP_MQ_ENABLED=true` |

### 3.3 启动前自检清单

- [ ] MySQL 数据库 `translation` 已创建并执行 `database/01~03` 脚本
- [ ] Redis 可连接（未设密码时 `REDIS_PASSWORD` 留空）
- [ ] MinIO 已启动且账号密钥正确（桶不存在会自动创建）
- [ ] 若需要真实翻译 / 润色 / 质量评估，已设置 `DASHSCOPE_API_KEY`、`ALIYUN_ACCESS_KEY_ID/SECRET`
- [ ] 生产环境已替换 `JWT_SECRET`、`DB_PASSWORD` 等默认凭据
