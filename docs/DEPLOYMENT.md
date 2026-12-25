# 部署与运维指南

本文档覆盖本地开发启动、依赖中间件准备、生产部署检查清单、Nginx 反向代理、监控与常见故障排查。

---

## 1. 本地开发启动

### 1.0 一键启动（Docker Compose，推荐）

仓库已内置 `Dockerfile`（多阶段构建，JDK 21）、`docker-compose.yml`（`mysql:8.0` + `redis:7-alpine` + S3 兼容对象存储 `rustfs/rustfs`（服务名仍为 `minio`）+ `app`）、`.env.example` 与 `.dockerignore`，在装有 Docker Compose v2 的环境可直接：

```bash
cp .env.example .env    # 修改 MYSQL_ROOT_PASSWORD / MINIO_* / JWT_SECRET；可选填 DASHSCOPE_API_KEY（非 DashScope 端点另设 DASHSCOPE_BASE_URL / DASHSCOPE_MODEL）
docker compose up -d --build
docker compose ps       # 4 个容器健康
curl http://localhost:7002/actuator/health   # {"status":"UP"}
```

- MySQL 首次启动自动执行挂载的 `database/01~04*.sql`（仅首次空数据卷时执行；不挂载真实数据 dump）；
- 应用镜像默认激活 `prod` profile（`application-prod.yml`）；健康检查依赖 `/actuator/health`；
- 对象存储：应用仍使用 MinIO Java SDK 访问 S3 API；Compose 的 `minio` 服务使用 `rustfs/rustfs:latest`（MinIO 官方 Docker Hub 镜像已下架），环境变量沿用 `MINIO_*` 命名并在 Compose 内映射到 `RUSTFS_*`；需要 `MINIO_ENDPOINT=http://minio:9000`、`MINIO_ACCESS_KEY/MINIO_SECRET_KEY`（同一组凭证用于 RustFS 控制台 9001）；
- 构建加速：可在 `.env` 设 `MAVEN_MIRROR_URL=https://repo.huaweicloud.com/repository/maven/`（Docker 构建时写入 Maven `settings.xml`）；
- 大模型：`DASHSCOPE_API_KEY` 可填任意 OpenAI 兼容端点 Key；非 DashScope 端点另设 `DASHSCOPE_BASE_URL`（完整 `/chat/completions` 地址）。模型按用途分离：`DASHSCOPE_MODEL` 用于在线翻译等普通 LLM 能力（实测 `deepseek-v4.1-flash-1017`），`DASHSCOPE_AGENT_MODEL` 用于 Agent 编排（实测 `deepseek-v4.1-flash-1214`，留空则复用 `DASHSCOPE_MODEL`）；
- 详细步骤、Docker 截图清单（DKR-01~06）与华为云 ECS 部署见 `deliverables/06-Docker部署文档.md`、`deliverables/07-华为云部署文档.md`；
- 重置全部数据：`docker compose down -v`（会删除数据卷，谨慎）。

> 如需手工在本机准备中间件，可继续参考下方 1.1~1.3。

### 1.1 手工准备中间件（Docker Compose 示例）

以下为**本地依赖中间件**（仅 mysql/redis/minio）的参考示例，适用于不使用仓库根目录 `docker-compose.yml` 时手工启动依赖：

```yaml
services:
  mysql:
    image: mysql:8.0
    container_name: translation-mysql
    environment:
      MYSQL_ROOT_PASSWORD: "123456"
      MYSQL_DATABASE: "translation"
    command: --character-set-server=utf8mb4 --collation-server=utf8mb4_unicode_ci
    ports:
      - "3306:3306"
    volumes:
      - mysql-data:/var/lib/mysql

  redis:
    image: redis:7
    container_name: translation-redis
    ports:
      - "6379:6379"

  minio:
    # S3 兼容对象存储（MinIO 官方 Docker Hub 镜像已下架，使用 RustFS；应用仍走 MinIO SDK）
    image: rustfs/rustfs:latest
    container_name: translation-minio
    environment:
      RUSTFS_ACCESS_KEY: minioadmin
      RUSTFS_SECRET_KEY: minioadmin
    ports:
      - "9000:9000"
      - "9001:9001"
    volumes:
      - minio-data:/data

volumes:
  mysql-data:
  minio-data:
```

启动后：

```bash
docker compose up -d
# 初始化数据库
mysql -h 127.0.0.1 -u root -p123456 translation < database/01_create_tables.sql
mysql -h 127.0.0.1 -u root -p123456 translation < database/02_init_data.sql
mysql -h 127.0.0.1 -u root -p123456 translation < database/03_create_indexes.sql
```

### 1.2 启动应用

```bash
# JDK 21 环境
java -version   # 应为 21.x

# 通过环境变量注入配置（PowerShell 使用 $env:NAME = "value"）
export DB_PASSWORD=123456
export DASHSCOPE_API_KEY=sk-xxxx                          # 任意 OpenAI 兼容端点 Key
# export DASHSCOPE_BASE_URL=https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions
# export DASHSCOPE_MODEL=deepseek-v4.1-flash-1017        # 在线翻译等普通 LLM 能力（兼容端点示例）
# export DASHSCOPE_AGENT_MODEL=deepseek-v4.1-flash-1214  # Agent 编排专用（可选，留空复用 DASHSCOPE_MODEL）
export ALIYUN_ACCESS_KEY_ID=xxxx
export ALIYUN_ACCESS_KEY_SECRET=xxxx

mvn spring-boot:run
```

启动后验证：

```bash
curl -I http://localhost:7002/                              # 页面应返回 200
curl http://localhost:7002/actuator/health                  # {"status":"UP"}
curl http://localhost:7002/api/translation/health -H "Authorization: Bearer <token>"
curl -s -o /dev/null -w "%{http_code}\n" http://localhost:7002/agent   # 200
```

> `pom.xml` 已引入 `spring-boot-starter-actuator` 与 `micrometer-registry-prometheus`，`/actuator/health`、`/actuator/metrics`、`/actuator/prometheus` 可用（本地实测均 200）；生产环境请按 [3.1 节](#31-健康检查与指标) 限制访问来源。

### 1.3 构建可执行 Jar

```bash
mvn clean package -DskipTests
java -jar target/translation-ai-agent-1.0.0.jar
```

运行测试：

```bash
mvn test
```

---

## 2. 生产部署检查清单

### 2.1 环境与运行时

- [ ] JDK 21（推荐 Temurin / Corretto LTS）
- [ ] MySQL 8.0+，`utf8mb4`，独立账号与强密码，定期备份
- [ ] Redis 6.0+，设置密码，禁止公网访问
- [ ] S3 兼容对象存储（Docker Compose 中为 RustFS 容器，应用使用 MinIO SDK）独立部署，使用强 AccessKey / SecretKey，桶设为私有
- [ ] （可选）RocketMQ 4.9+ / 5.x，用于订单 30 分钟延迟取消

### 2.2 必须覆盖的安全配置

| 配置 | 要求 |
| --- | --- |
| `JWT_SECRET` | 随机生成、长度 ≥ 32 字节，禁止使用源码中的开发默认值 |
| `DB_PASSWORD` | 强密码，不用默认 `123456` |
| `REDIS_PASSWORD` | 生产环境设置密码 |
| `MINIO_ACCESS_KEY` / `MINIO_SECRET_KEY` | 替换默认 `minioadmin` |
| `DASHSCOPE_API_KEY`、`ALIYUN_ACCESS_KEY_ID`、`ALIYUN_ACCESS_KEY_SECRET` | 使用 RAM 子账号最小权限密钥；非 DashScope 端点同时设置 `DASHSCOPE_BASE_URL`（完整 `/chat/completions` 地址）与 `DASHSCOPE_MODEL` |
| `PAY_ALIPAY_*`、`PAY_WECHAT_*` | 生产参数与证书路径；私钥文件不进入仓库 |
| `APP_BASE_URL` | 设置为真实公网访问地址，保证 Mock 收银台链接正确（如启用） |
| `PAY_ALIPAY_NOTIFY_URL`、`PAY_WECHAT_NOTIFY_URL` | 设置为公网可回调地址，并在应用侧补充验签回调接口 |

### 2.3 建议收敛的默认配置

| 配置项 | 当前默认 | 生产建议 |
| --- | --- | --- |
| `spring.jpa.hibernate.ddl-auto` | `update` | `validate` 或 `none`（表结构变更走 SQL 脚本） |
| `spring.jpa.show-sql` | `true` | `false` |
| `logging.level.org.hibernate.*` | `DEBUG` / `TRACE` | `WARN`（TRACE 会输出 SQL 参数，存在敏感信息泄露风险） |
| `logging.level.cn.net.hbl.ai.translation` | `DEBUG` | `INFO` |
| `spring.thymeleaf.cache` | `false` | `true` |
| `management.endpoint.health.show-details` | `always`（基础）/ `never`（prod profile） | 生产建议 `never` 或 `when-authorized`（`application-prod.yml` 已设为 `never`） |
| `management.endpoints.web.exposure.include` | `health,info,metrics,prometheus` | Actuator 端点默认不经过 JWT 拦截；仅内网/安全组暴露 `/actuator/**`，或收敛为 `health` |
| `WebConfig` CORS | `allowedOriginPatterns("*")` + `allowCredentials(true)` | 修改为明确的前端域名白名单 |
| 支付确认逻辑 | `/api/payment/pay`、`/api/payment/confirm` 为模拟成功 | 接入官方异步通知验签，移除/禁用模拟接口 |

### 2.4 systemd 服务示例

`/etc/systemd/system/translation-ai-agent.service`：

```ini
[Unit]
Description=Translation AI Agent
After=network.target

[Service]
User=translation
WorkingDirectory=/opt/translation-ai-agent
EnvironmentFile=/opt/translation-ai-agent/.env
ExecStart=/usr/bin/java -Xms512m -Xmx2g -jar /opt/translation-ai-agent/translation-ai-agent-1.0.0.jar --spring.profiles.active=prod
Restart=on-failure
RestartSec=5
SuccessExitStatus=143

[Install]
WantedBy=multi-user.target
```

`.env` 示例（权限设为 `600`）：

```properties
DB_URL=jdbc:mysql://127.0.0.1:3306/translation?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true
DB_USERNAME=translation
DB_PASSWORD=change-me
REDIS_HOST=127.0.0.1
REDIS_PORT=6379
REDIS_PASSWORD=change-me
REDIS_DATABASE=2
MINIO_ENDPOINT=http://127.0.0.1:9000
MINIO_ACCESS_KEY=change-me
MINIO_SECRET_KEY=change-me
MINIO_BUCKET=translation-prod
JWT_SECRET=replace-with-a-random-secret-at-least-32-bytes-long
DASHSCOPE_API_KEY=sk-xxxx
DASHSCOPE_BASE_URL=https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions   # 可改为任意 OpenAI 兼容端点完整地址
DASHSCOPE_MODEL=deepseek-v4.1-flash-1017                                                 # 在线翻译等普通 LLM 能力（随端点调整）
DASHSCOPE_AGENT_MODEL=deepseek-v4.1-flash-1214                                           # Agent 编排（可选，留空复用 DASHSCOPE_MODEL）
ALIYUN_ACCESS_KEY_ID=xxxx
ALIYUN_ACCESS_KEY_SECRET=xxxx
APP_BASE_URL=https://translate.example.com
APP_MQ_ENABLED=false
```

```bash
sudo systemctl daemon-reload
sudo systemctl enable --now translation-ai-agent
sudo journalctl -u translation-ai-agent -f
```

### 2.5 Nginx 反向代理（含 SSE 支持）

对话翻译的 SSE 流式接口（`/api/chat/**/stream`、`/events`、`/auto-reply`）需要关闭代理缓冲并放宽读超时：

```nginx
server {
    listen 443 ssl http2;
    server_name translate.example.com;

    ssl_certificate     /etc/nginx/certs/fullchain.pem;
    ssl_certificate_key /etc/nginx/certs/privkey.pem;

    client_max_body_size 100m;

    location / {
        proxy_pass http://127.0.0.1:7002;
        proxy_http_version 1.1;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_read_timeout 300s;
    }

    # SSE 流式接口：关闭缓冲，避免事件被合并/延迟
    location ~ ^/api/chat/.*/(stream|events|auto-reply)$ {
        proxy_pass http://127.0.0.1:7002;
        proxy_http_version 1.1;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_buffering off;
        proxy_cache off;
        proxy_read_timeout 300s;
        add_header X-Accel-Buffering no;
    }

    # WebSocket（STOMP 端点 /ws/chat、/ws/translation）
    location /ws/ {
        proxy_pass http://127.0.0.1:7002;
        proxy_http_version 1.1;
        proxy_set_header Upgrade $http_upgrade;
        proxy_set_header Connection "upgrade";
        proxy_read_timeout 300s;
    }

    # 监控端点仅限内网（需先在 pom.xml 引入 spring-boot-starter-actuator）
    location /actuator/ {
        allow 10.0.0.0/8;
        deny all;
        proxy_pass http://127.0.0.1:7002;
    }
}
```

---

## 3. 监控与运维

### 3.1 健康检查与指标

`pom.xml` 已引入 `spring-boot-starter-actuator` 与 `micrometer-registry-prometheus`，`application.yml` 的 `management.*` 配置生效；本地实测以下端点可直接访问（`prod` profile 下健康检查仅返回 `{"status":"UP"}`，不显示详情）：

| 端点 | 说明 |
| --- | --- |
| `GET /actuator/health` | 应用与依赖健康状态；Dockerfile/Compose 健康检查探针 |
| `GET /actuator/metrics` | 指标列表与单项指标（如 `http.server.requests`、`jvm.memory.used`） |
| `GET /actuator/prometheus` | Prometheus 格式指标，可接入 Grafana 告警 |
| `GET /api/translation/health` | 业务健康检查（需登录令牌） |
| `GET /agent`、`/api/agent/**` | AI 智能体页面与接口（接口需登录；未配置 Key 时走规则降级） |

> 安全提示：Actuator 端点当前未经 JWT 拦截器保护，生产部署请通过华为云安全组/Nginx 仅允许内网访问 `/actuator/**`，或进一步引入 Spring Security 限制。

### 3.2 日志

- 控制台与文件输出：`logs/translation-assistant.log`（`logging.file.name`）。
- 关键日志标识：
  - `[MQ] scheduled cancel for orderNo=...` / `[MQ] failed to schedule cancel...`
  - `任务进度: taskId=..., progress=...%, message=...`
  - `调用 Qwen 翻译失败` / `阿里云翻译失败` / `使用启发式质量评估`
  - `[DEV] 已生成登录验证码`

### 3.3 关键数据与存储

| 资源 | 位置 | 说明 |
| --- | --- | --- |
| 登录会话 | Redis `auth:token:{token}` | TTL 7 天，用户登出时删除 |
| 原始文档 / 译文 | S3 兼容对象存储（Compose 中为 RustFS）`original/`、`translated/` | 对象名带 UUID；页面下载走后端流式代理 `/api/document/download/{id}`、`/download-original/{id}`（预签名 URL 指向容器内网 `minio:9000`，不直接给浏览器） |
| 业务数据 | MySQL `translation` 库 | 22 张表 + 4 个统计视图 |
| 延迟取消消息 | RocketMQ Topic `membership-order-cancel` | 仅 `APP_MQ_ENABLED=true` 时消费 |

### 3.4 备份建议

- MySQL：每日全量 `mysqldump` + binlog 增量；恢复演练。
- 对象存储（Compose 中为 RustFS 的 `minio-data` 卷）：使用 `mc mirror` 或存储层快照定期备份 `translation-dev`（生产桶）数据。
- 配置：`.env` 与证书私钥单独加密保管，禁止提交到 Git。

---

## 4. 故障排查

| 现象 | 可能原因 | 处理方式 |
| --- | --- | --- |
| 启动报 `阿里云翻译服务配置不完整` | `ai.aliyun.access-key-id/secret` 为空 | 保留占位默认值或配置环境变量 |
| 启动报 Redis 连接失败 | Redis 未启动 / 密码错误 / DB 配置错误 | 检查 `REDIS_HOST/PORT/PASSWORD/DATABASE` |
| 启动报数据库连接失败 | MySQL 未启动、库不存在、账号密码错误 | 检查 `DB_URL/DB_USERNAME/DB_PASSWORD`，确认已建库建表 |
| 接口返回 401 `Missing token` / `Session expired` | 未携带令牌，或 Redis 中会话已过期/被清理 | 重新登录获取 `token`；检查 Redis 连接与 `auth:token:*` 键 |
| 登录后立刻 401 | 多实例部署但 Redis 不一致或 `JWT_SECRET` 不一致 | 统一 Redis 与 `JWT_SECRET` 配置 |
| 翻译返回 `status=ERROR`，提示点数不足 | 用户点数余额与会员配额均不足 | 充值/开通会员，或调整 `app.points.*` / 赠送点数 |
| 翻译结果像演示数据 | 使用的引擎未接入（如 `GOOGLE`）或真实密钥未配置/调用失败 | 使用 `ALIBABA_CLOUD` / `QWEN` 并配置对应密钥 |
| 润色/质量评估报未配置 DashScope / Agent 显示规则降级 | 未设置 `DASHSCOPE_API_KEY`；或非 DashScope 端点未设 `DASHSCOPE_BASE_URL`/`DASHSCOPE_MODEL`；或端点/模型异常 | 设置环境变量（`DASHSCOPE_BASE_URL` 需为完整 `/chat/completions` 地址，模型需支持 tools/function calling）并查看日志 `Agent 大模型调用失败`；质量评估会自动使用启发式结果，Agent 自动规则降级 |
| 文档上传报不支持格式 | 扩展名不在 8 种支持格式内 | 转换文件格式后重试 |
| 文档任务停在 `PAUSED` | 异步翻译线程异常（文档损坏、存储不可用、翻译服务异常） | 查看日志中 `翻译任务执行失败` 的异常信息，修复后重新调用 `/api/document/start/{id}` |
| 文档下载 404 | 任务未完成或 `translatedFilePath` 为空 | 先查询 `/api/document/progress/{id}`，状态为 `COMPLETED` 再下载 |
| 扫码支付返回 `http://localhost:7002/mock/...` | 支付参数未配置或预下单失败（降级 Mock） | 配置支付参数并检查日志 `支付宝预创建降级` / `微信预下单降级`；设置 `APP_BASE_URL` 为可访问地址 |
| 订单 30 分钟未自动取消 | RocketMQ 未部署或 `app.mq.enabled=false` | 部署 RocketMQ 并设置 `APP_MQ_ENABLED=true`；过期订单在支付校验时也会被置为 `CANCELLED` |
| 验证码收不到 | 验证码为演示实现，未对接短信服务商 | 登录/注册弹窗默认使用“手机号 + 密码”（无需验证码）；若切换到验证码方式，查看后端日志中的 `[DEV] 已生成登录验证码`；生产需接入短信网关 |
| SSE 无输出或一次性返回 | 反向代理开启了响应缓冲 | 参考 Nginx 配置关闭 `proxy_buffering` 并设置 `X-Accel-Buffering: no` |
| 文件上传 413 | 超过 50MB 文件 / 100MB 请求限制 | 调整 `spring.servlet.multipart.*` 与 Nginx `client_max_body_size` |
