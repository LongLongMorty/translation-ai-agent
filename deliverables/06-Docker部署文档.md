# 智能翻译助手（translation-ai-agent）Docker 部署文档

| 项目 | 内容 |
| --- | --- |
| 课程 | 软件体系结构（2026 年秋季学期） |
| 项目 | 智能翻译助手（translation-ai-agent）· AI Agent / 大模型应用方向 |
| 小组 | 【待填：第 X 小组 / 成员名单】 |
| 文档版本 | v1.0（2026-12-25） |
| 部署方式 | Docker 多阶段镜像 + Docker Compose（MySQL + Redis + MinIO + App） |

---

## 1. 部署架构

```mermaid
flowchart LR
    subgraph Host["宿主机（VMware 虚拟机 / 华为云 ECS / 本地）"]
        subgraph Compose["Docker Compose 网络（默认 bridge）"]
            App["app 容器<br/>translation-ai-agent:1.0.0<br/>端口 7002<br/>profile=prod · 非 root · healthcheck"]
            MySQL[("mysql 容器<br/>mysql:8.0<br/>volume mysql-data<br/>初始化脚本 01~04")]
            Redis[("redis 容器<br/>redis:7-alpine<br/>volume redis-data")]
            MinIO[("minio 容器<br/>minio/minio<br/>volume minio-data<br/>9000 API / 9001 控制台")]
        end
        Browser["浏览器<br/>http://主机IP:7002"]
    end
    Browser --> App
    App --> MySQL
    App --> Redis
    App --> MinIO
    App -. 可选 .-> DashScope["DashScope / 阿里云 MT（公网 HTTPS）"]
```

### 1.1 容器与文件清单

| 文件 | 作用 |
| --- | --- |
| `Dockerfile` | 多阶段构建：`maven:3.9-eclipse-temurin-21` 编译打包 → `eclipse-temurin:21-jre` 运行；安装 curl/tzdata、创建非 root 用户 `appuser`、暴露 7002、`HEALTHCHECK` 调 `/actuator/health`、默认激活 `prod` profile |
| `docker-compose.yml` | 编排 `mysql`、`redis`、`minio`、`app` 四个服务；数据卷 `mysql-data/redis-data/minio-data/app-logs`；服务健康检查与 `depends_on: condition: service_healthy` |
| `.dockerignore` | 排除 `target/`、`.git/`、`docs/`、`deliverables/`、`scripts/`、`database/translation_init_2025-12-01.sql`、`*.pdf`、`*.md`、`.env*` 等 |
| `.env.example` | 环境变量模板（复制为 `.env` 使用；`.env` 已被 `.gitignore` 忽略） |
| `database/01~04*.sql` | 由 compose **逐个文件只读挂载** 到 MySQL 容器 `/docker-entrypoint-initdb.d/`，首次初始化自动执行（不含真实数据 dump） |
| `src/main/resources/application-prod.yml` | 生产 profile：关闭 SQL 日志、INFO 级别、模板缓存、健康检查不展示详情 |
| `pom.xml`（新增依赖） | `spring-boot-starter-actuator`、`micrometer-registry-prometheus`，用于容器健康检查与监控指标 |

---

## 2. 环境要求

| 项目 | 要求 | 说明 |
| --- | --- | --- |
| 操作系统 | Linux（Ubuntu 22.04 推荐）或 Windows/macOS + Docker Desktop | 华为云 ECS 使用 Ubuntu 22.04 |
| Docker Engine | 24.x 及以上 | 支持 Compose v2 插件 |
| Docker Compose | v2（`docker compose` 命令） | 若仅有 `docker-compose` 1.29+ 也可运行（建议升级 v2） |
| 资源 | 建议 2 vCPU / 4 GiB 内存 / 20 GiB 磁盘起 | 同时运行 4 个容器与 Maven 构建缓存；内存不足可加 Swap |
| 网络 | 构建阶段可访问 Maven 仓库/Docker Hub（或镜像加速）；运行时可选访问 DashScope | 无外网时需预先准备镜像与依赖；规则降级可离线演示 |
| 端口 | `7002`（应用必需）；`9001`/`9000`（MinIO 控制台/API，按需） | 注意 MySQL/Redis 未映射到宿主机，避免端口冲突 |

---

## 3. 一键部署步骤

### 3.1 准备项目与 `.env`

```bash
# 进入项目根目录（包含 Dockerfile 与 docker-compose.yml）
cd translation-ai-agent-master

# 复制环境变量模板并按需修改（必须修改密码/密钥）
cp .env.example .env
vi .env
```

`.env` 关键变量（完整见 `.env.example`）：

| 变量 | 示例值 | 是否必须修改 | 说明 |
| --- | --- | --- | --- |
| `MYSQL_ROOT_PASSWORD` | `change-me-strong-password` | 是 | MySQL root 密码，也是应用连接数据库密码 |
| `MINIO_ACCESS_KEY` / `MINIO_SECRET_KEY` | `minioadmin` / `change-me` | 是 | MinIO 控制台与 S3 凭证 |
| `MINIO_BUCKET` | `translation-dev` | 可选 | 应用启动时若桶不存在自动创建 |
| `JWT_SECRET` | 至少 32 字节随机串 | 是 | 生产必须替换默认值 |
| `DASHSCOPE_API_KEY` | 空 或 `sk-xxxx` | 可选 | 不填 → Agent 走规则降级；填写 → 真实 LLM function calling |
| `ALIYUN_ACCESS_KEY_ID` / `ALIYUN_ACCESS_KEY_SECRET` | 空/占位 | 可选 | 阿里云机器翻译引擎密钥 |
| `APP_PORT` | `7002` | 可选 | 宿主机映射端口 |
| `APP_BASE_URL` | `http://<主机IP>:7002` | 云上建议设置 | 对外访问地址（Mock 收银台链接等） |

### 3.2 构建并启动

```bash
# 方式一：构建镜像并后台启动全部服务
docker compose up -d --build

# 方式二：分步执行（便于截图/排错）
docker compose build app           # 构建应用镜像（多阶段）
docker compose up -d               # 启动 mysql/redis/minio/app
```

> 首次 `docker compose up --build` 会下载 Maven 基础镜像、JRE 镜像及 Maven 依赖，耗时取决于网络；如拉取慢，可在 Docker Desktop/`/etc/docker/daemon.json` 配置镜像加速后重试。

### 3.3 查看状态与日志

```bash
docker compose ps                      # 查看 4 个容器与健康状态
docker images | grep translation       # 查看构建的镜像 translation-ai-agent:1.0.0
docker compose logs -f app             # 应用日志（启动完成日志：Started TranslationAiAgentApplication）
docker compose logs -f mysql           # 查看初始化 SQL 执行情况
```

预期：`mysql`、`redis`、`minio`、`app` 均为 `healthy`（或 `running`），`app` 日志显示 `The following 1 profile is active: "prod"` 与 `Started TranslationAiAgentApplication`。

### 3.4 验证部署

```bash
# 1) 健康检查（容器与宿主机均可）
curl http://localhost:7002/actuator/health
# 预期：{"status":"UP"}

# 2) 监控指标（可选）
curl -s -o /dev/null -w "%{http_code}\n" http://localhost:7002/actuator/prometheus

# 3) 页面可访问
curl -s -o /dev/null -w "%{http_code}\n" http://localhost:7002/        # 200
curl -s -o /dev/null -w "%{http_code}\n" http://localhost:7002/agent   # 200
```

浏览器操作：

1. 打开 `http://<主机IP>:7002/` → 右上角“登录”弹窗，切换注册/登录，使用手机号 + 密码注册新账号（例如 `13900000001 / test123456`）；
2. 登录后点击顶部导航“AI 智能体”（或直接访问 `/agent`）；
3. 在输入框填写“把‘人工智能正在改变世界’翻译成英文并评估质量”，点击“交给 Agent 处理”；
4. 观察右侧工具列表（7 个）、最终答复（译文 + 质量评分 + 建议）与执行步骤时间线（规划/工具调用/工具结果/最终答复）；
5. 若已配置 `DASHSCOPE_API_KEY`，页面徽标不再显示“规则降级”，步骤中出现“模型决策：调用工具 [...]”；未配置时显示“规则降级”属于正常降级行为。

---

## 4. 初始化与数据持久化机制

1. **MySQL 首次初始化**：仅在数据卷 `mysql-data` 为空时，MySQL 官方入口脚本按文件名字典序执行 `/docker-entrypoint-initdb.d/` 下挂载的 `01_create_tables.sql` → `02_init_data.sql` → `03_create_indexes.sql` → `04_agent_tables.sql`。
2. **重启不重复执行**：之后 `docker compose restart` / `up -d` 不会重新执行初始化脚本；需要重新初始化时执行 `docker compose down -v`（**会删除所有数据卷，请谨慎**）。
3. **表结构自愈**：应用配置 `spring.jpa.hibernate.ddl-auto=update`，实体新增字段/表（如 `moments`、Agent 两张表）启动时自动补齐；本次同时提供 `04_agent_tables.sql` 便于纯 SQL 初始化（已修复初始化脚本中的 `user_id` 类型不兼容问题并在 MySQL 8.0.35 验证）。
4. **MinIO**：`MinioConfig.minioClient()` 启动时检查 `minio.bucketName`，不存在则自动创建；数据存于命名卷 `minio-data`。
5. **Redis**：`redis:7-alpine` 以 `--appendonly yes` 启动，数据存于 `redis-data`；**注意**：若重建 Redis 数据卷会清空登录会话（用户需重新登录）。
6. **日志**：应用日志写入容器 `/app/logs/translation-assistant.log`，映射到命名卷 `app-logs`；实时查看用 `docker compose logs -f app`。

---

## 5. 常用运维命令

```bash
# 启动 / 停止 / 重启
docker compose up -d
docker compose stop
docker compose restart app
docker compose down                       # 停止并删除容器（数据卷保留）

# 查看与排错
docker compose ps
docker compose logs --tail=200 app
docker compose exec app ls -l /app/logs
docker stats --no-stream

# 更新代码后重新构建并滚动重启应用
git pull   # 或上传新代码
docker compose up -d --build app

# 单独重建某服务（如修改 .env 后）
docker compose up -d --force-recreate app

# 备份数据库（输出到宿主机当前目录）
docker compose exec -T mysql sh -c 'exec mysqldump -uroot -p"$MYSQL_ROOT_PASSWORD" --single-transaction translation' > backup_translation.sql

# 查看数据卷
docker volume ls | grep translation

# 彻底清理（含数据卷，慎用）
docker compose down -v --rmi local
```

**镜像发布（可选，用于华为云 SWR 或私有仓库）**

```bash
docker build -t translation-ai-agent:1.0.0 .
docker tag translation-ai-agent:1.0.0 swr.cn-north-4.myhuaweicloud.com/<组织名>/translation-ai-agent:1.0.0
docker login -u <区域用户名> swr.cn-north-4.myhuaweicloud.com
docker push swr.cn-north-4.myhuaweicloud.com/<组织名>/translation-ai-agent:1.0.0
```

> 推送 SWR 后，在 ECS 上 `docker pull` 并把 `docker-compose.yml` 中 `app.build` 注释/改为 `image: swr...` 即可只拉镜像运行（详见 `07-华为云部署文档.md` 可选章节）。

---

## 6. 本次部署验证状态与截图清单

### 6.1 已完成的本地验证（2026-12-25）

| 验证项 | 命令 | 结果 |
| --- | --- | --- |
| Compose/Prod YAML 解析 | `python -c "import yaml; yaml.safe_load(open('docker-compose.yml'...)); yaml.safe_load(open('application-prod.yml'...))"` | 通过（4 服务：mysql/redis/minio/app） |
| Compose 配置合法性 | `docker compose -f docker-compose.yml config --services` | 输出 `minio mysql redis app`（本机 Docker CLI 可用，无需守护进程） |
| 产物层面等效验证 | 本机直接运行 `java -jar target/translation-ai-agent-1.0.0.jar --spring.profiles.active=prod` | `/actuator/health`=`{"status":"UP"}`；`/actuator/prometheus`、`/actuator/metrics` 200；`/`、`/agent` 200；无 SQL 调试日志 |
| SQL 初始化验证 | 本机 MySQL 8.0.35 顺序执行 `database/01~04` | 全部 exit=0；25 张基础表 + 4 视图 |
| 单元测试 | `mvn -B -Djava.version=17 test` | 35 个测试通过，BUILD SUCCESS |
| **Docker 镜像构建与 Compose 启动** | `docker compose up -d --build` | **未在本机执行**（Docker Desktop 守护进程未启动且镜像拉取网络受限），请在 VM/ECS 上执行并按下方清单补截图 |

### 6.2 截图清单（截图 + 文字说明）

| 编号 | 截图内容 | 建议操作命令 / 位置 | 建议文件名 | 文字说明要点 |
| --- | --- | --- | --- | --- |
| DKR-01 | Dockerfile 与 compose 文件说明 | IDE 打开 `Dockerfile`、`docker-compose.yml` | `dkr-01-files.png` | 说明多阶段构建、非 root、健康检查、依赖顺序 |
| DKR-02 | 镜像构建成功 | 终端执行 `docker compose build app` 后截图输出末尾；再执行 `docker images` | `dkr-02-build-and-images.png` | 说明生成 `translation-ai-agent:1.0.0` 镜像与构建阶段 |
| DKR-03 | 一键启动与健康状态 | 执行 `docker compose up -d --build`、`docker compose ps` | `dkr-03-compose-ps.png` | 4 容器均 healthy；MySQL 初始化脚本挂载生效 |
| DKR-04 | 容器日志与健康检查 | 执行 `docker compose logs --tail=60 app`、`curl http://localhost:7002/actuator/health` | `dkr-04-logs-health.png` | 说明 prod profile 激活、Started 日志、health UP |
| DKR-05 | 浏览器访问与 Agent 演示 | 浏览器打开 `http://localhost:7002/agent`，执行一次任务并截图 | `dkr-05-agent-page.png` | 说明容器化部署后功能正常（可参考已采集的 `assets/screenshots/ui-agent-result.png`） |
| DKR-06 | 停止/维护命令（可选） | 执行 `docker compose restart app`、`docker compose ps` | `dkr-06-ops.png` | 说明运维管理能力 |

> 【截图占位：DKR-01 ~ DKR-06】——请小组在 VMware 虚拟机中执行并截图替换；若暂时无法运行 Docker，至少保留已采集的 DKR-05 等效截图（本地 prod profile 运行）并在文字中说明。

---

## 7. 常见问题（FAQ）

| 现象 | 可能原因 | 处理方式 |
| --- | --- | --- |
| `docker compose` 命令不存在 | 未安装 Compose v2 插件 | Ubuntu：`apt-get install docker-compose-plugin`；或使用 `docker compose` 新版 |
| `docker compose build` 下载依赖很慢/失败 | 网络访问 Maven/Docker Hub 慢 | 配置 Docker 镜像加速；Maven 使用阿里云镜像（`settings.xml`）；或先在能联网环境构建镜像后导出 `docker save` 上传 |
| `app` 容器一直重启 | MySQL 初始化未完成/密码不一致/内存不足 | 查看 `docker compose logs app mysql`；确认 `.env` 中 `MYSQL_ROOT_PASSWORD` 与数据库初始化一致；内存不足增加 Swap（≥2GB） |
| `mysql` 容器不健康 | 首次初始化 SQL 执行失败或磁盘不足 | 查看 `docker compose logs mysql`；本机已验证 01~04 在 MySQL 8.0.35 直接执行成功；可用 `docker compose down -v` 清空卷后重试（会清数据） |
| `minio` 容器不健康 | 镜像未内置 curl 或启动慢 | `docker compose logs minio`；可选去掉 minio healthcheck 或等待后重试；不影响应用启动（MinIO 不可达时应用启动只告警） |
| 7002 端口被占用 | 宿主机已有服务 | 修改 `.env` 中 `APP_PORT=17002` 后重新 `up -d`，访问对应端口 |
| Agent 显示“规则降级” | 未设置 `DASHSCOPE_API_KEY` 或 LLM 请求失败 | 属于设计内降级；在 `.env` 设置有效 Key 后 `docker compose up -d --force-recreate app` |
| 上传文档失败 | MinIO 未就绪/桶未创建 | 确认 minio healthy 且 `MINIO_ENDPOINT=http://minio:9000`；重启 app 重新建桶 |
| 页面无样式/JS 报错 | 反向代理/缓存问题 | 浏览器强制刷新；本机直连 7002 验证 |
| 想看更详细日志 | prod profile 默认 INFO | 临时在 `.env` 添加 `LOGGING_LEVEL_CN_NET_HBL_AI_TRANSLATION=DEBUG` 或修改 `application-prod.yml` 后重启 |
