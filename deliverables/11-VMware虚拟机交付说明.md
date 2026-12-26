# VMware 虚拟机交付说明

> 对应作业 PDF 第 8 页「提交内容 2) VMware 虚拟机（集成开发环境 + 源代码对应的 project、docker 执行环境、docker 封装和云端部署的配置文档，虚拟机登录密码 123456）」

## 1. 虚拟机概况

| 项目 | 内容 |
| --- | --- |
| 虚拟化平台 | VMware Workstation 16.2.3（本机 `D:\vm\`） |
| 虚拟机文件 | `D:\vm\morty.vmx`（Ubuntu 20.04.6 LTS 64 位，内核 5.15） |
| 规格 | 4 vCPU / 8 GB 内存 / 44 GB 根分区（ext4） |
| 网络 | VMware NAT（VMnet8），`ens33` DHCP（实测 `192.168.226.129`） |
| 登录账号 | 用户名 **`morty`**，密码 **`123456`**（`sudo` 同密码） |
| 主机名 | `ubuntu` |
| 快照 | 原有 `快照 1`；新增 `before-translation-ai-agent-setup`（配置前状态，可用于回滚） |

## 2. 集成开发环境与依赖（均已安装并实测）

| 组件 | 版本 / 位置 |
| --- | --- |
| JDK | Temurin OpenJDK **21.0.13.1**，`/opt/jdk-21`（`java -version` 可用，`/etc/profile.d/jdk21.sh` 与 `~/.bashrc` 已配置） |
| Maven | Apache Maven **3.9.16**，`/opt/maven`；`~/.m2/settings.xml` 已配置华为云镜像 |
| IntelliJ IDEA | **2025.3**（`/opt/idea`）；应用菜单、桌面均有「IntelliJ IDEA」与「打开项目 translation-ai-agent」快捷方式 |
| Docker | Docker Engine **28.1.1** + Docker Compose **v2.35.1**（开机自启，已配置镜像加速，`morty` 已加入 `docker` 组） |
| 其他 | Git、curl、wget、浏览器、Python 3 等系统自带工具 |

## 3. 项目与部署配置文档（虚拟机内）

- **项目源码**：`/home/morty/translation-ai-agent`
  - 由当前 GitHub 仓库（提交 `8e98047` 之后的本地工作区）打包导入，已排除 `.git`、`target`、`logs`、`配置.txt`、`软件体系结构-小组大作业.pdf`、`docs/reppit`
  - `.env` 权限 `600`，为本地测试配置（MySQL/RustFS/JWT 测试密码，`DASHSCOPE_API_KEY` 等为空，**不含任何真实密钥**）
- **桌面文档目录**：`/home/morty/桌面/部署配置文档与截图/`
  - `05-源码结构文档.docx`、`06-Docker部署文档.docx`、`07-华为云部署文档.docx`（已含 HW-01/02/03/04 与 6.3 公网截图）
  - `config/`：`Dockerfile`、`docker-compose.yml`、`.env.example`、`application-prod.yml`
  - `screenshots/`：华为云控制台/终端截图、公网首页（浅/深色）、AI 智能体真实大模型与文档翻译实测截图
  - `部署说明.txt`：账号、路径、启停命令与说明

## 4. 虚拟机内实测记录

| 验证项 | 结果 |
| --- | --- |
| `mvn -B test`（项目根目录，JDK 21 + Maven 3.9.16） | `Tests run: 35, Failures: 0, Errors: 0, Skipped: 0`，`BUILD SUCCESS` |
| `docker compose up -d --build` | 镜像 `translation-ai-agent:1.0.0` 构建成功；`mysql` / `redis` / `minio` / `app` 4 容器全部 `healthy`，重启策略 `unless-stopped`（开机自动启动） |
| `curl http://localhost:7002/actuator/health` | `{"status":"UP"}` |
| 页面访问 | `/`、`/agent`、`/translate`、`/translate/batch`、`/document`、`/terminology`、`/history`、`/statistics`、`/profile`、`/settings`、`/membership`、`/orders`、`/help`、`/about`、`/api-docs`、`/moments` 均返回 200 |
| 演示账号 | 手机号 `13900000001`，密码 `test123456`，昵称「云端演示用户」；已开通包月会员（5000 配额）并赠送 5000 点（当前 4999 点） |
| AI 智能体（无 Key 规则降级） | 「查询我的点数余额」`COMPLETED`、5 步、`fallback=true`；「把“人工智能正在改变世界”翻译成英文并评估质量」`COMPLETED`、7 步（Mock 翻译 + 启发式评估，`fallback=true`） |
| 在线翻译（无 Key） | 返回 `status=ERROR` 与「DashScope API Key 未配置」提示，`usedPoints=0` 不扣点（符合设计） |
| 语言检测 | `POST /api/translation/detect-language`（`Bonjour tout le monde`）返回 `en`，置信度 0.974 |

> 说明：虚拟机内不配置真实大模型/云服务密钥，Agent 展示规则降级路径；真实大模型（`deepseek-v4.1-flash-1214` / `deepseek-v4.1-flash-1017`）与华为云 ECS 部署的实测截图与输出见 `06/07` 文档与 `deliverables/assets/screenshots/`。

## 5. 日常启动命令（虚拟机内）

```bash
cd /home/morty/translation-ai-agent
docker compose ps                 # 查看容器状态（开机后应自动启动）
docker compose up -d              # 如未启动则拉起
docker compose up -d --build      # 重新构建并启动（可选）
curl http://localhost:7002/actuator/health
mvn -B test                       # 35 个单元测试
```

## 6. 导出交付物（OVA）

- 导出文件：`E:\translation-ai-agent\vm-export\translation-ai-agent-ubuntu20.04.ova`
  - 大小：**16.43 GB**（17,638,646,784 字节）
  - SHA-256：`AC879BFCE1942FBD1AD8D573BFEAC5C92B2E0F2FC576C00E6B3CB6B1990C459A`
  - 格式：OVF 1.0 / OVA（`ovftool 4.4.3` 从关机状态导出；OVF Name=`morty`，`ubuntu64Guest`，虚拟磁盘 45 GB 容量 / 压缩后 16.8 GB；导出命令：`ovftool --acceptAllEulas D:\vm\morty.vmx E:\translation-ai-agent\vm-export\translation-ai-agent-ubuntu20.04.ova`）
- 导入方式：VMware Workstation →「文件 → 打开」选择 `.ova`（或命令行 `ovftool --acceptAllEulas <ova> <目标目录>/morty.vmx`），按提示导入后开机
- 开机后使用 `morty / 123456` 登录；4 个容器为 `unless-stopped` 会自动启动，若未启动执行 `cd /home/morty/translation-ai-agent && docker compose up -d`
- **导入自测（2026-12-26）**：已将 OVA 重新导入为测试副本并启动验证——`morty / 123456` 可登录（`sudo` 同密码）、4 个容器自动恢复为 `healthy`、`/actuator/health` 返回 `{"status":"UP"}`、演示账号 `13900000001 / test123456` 登录成功且余额 4999 点、项目源码与桌面文档/快捷方式完整；测试副本验证后已删除，仅保留 OVA 交付文件
- 可选：如需提交原始虚拟机文件夹，直接打包 `D:\vm\` 下 `morty.vmx`、`morty.nvram`、`morty.vmsd` 及关联 `Ubuntu 64 位-cl1*.vmdk`（需包含快照链；建议优先使用 OVA）
