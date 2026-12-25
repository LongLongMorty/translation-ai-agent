# -*- coding: utf-8 -*-
"""生成交付文档/PPT 使用的架构图、Agent 编排循环图、部署拓扑图、Agent ER 图。

依赖：matplotlib、pillow
输出：deliverables/assets/diagrams/*.png
"""
import os

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib import font_manager
from matplotlib.patches import FancyBboxPatch, FancyArrowPatch

BASE_DIR = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT_DIR = os.path.join(BASE_DIR, "deliverables", "assets", "diagrams")
os.makedirs(OUT_DIR, exist_ok=True)

# 中文字体
_font_candidates = [
    r"C:\Windows\Fonts\msyh.ttc",
    r"C:\Windows\Fonts\msyhbd.ttc",
    r"C:\Windows\Fonts\simhei.ttf",
    r"C:\Windows\Fonts\simsun.ttc",
    "/usr/share/fonts/truetype/noto/NotoSansCJK-Regular.ttc",
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc",
]
for _f in _font_candidates:
    if os.path.exists(_f):
        font_manager.fontManager.addfont(_f)
        matplotlib.rcParams["font.family"] = font_manager.FontProperties(fname=_f).get_name()
        break
matplotlib.rcParams["axes.unicode_minus"] = False

C_BLUE = "#1E3A8A"
C_BLUE_L = "#DBEAFE"
C_PURPLE = "#6D28D9"
C_PURPLE_L = "#EDE9FE"
C_GREEN = "#047857"
C_GREEN_L = "#D1FAE5"
C_AMBER = "#B45309"
C_AMBER_L = "#FEF3C7"
C_SLATE = "#334155"
C_SLATE_L = "#F1F5F9"
C_GRAY = "#64748B"
C_RED = "#B91C1C"
C_RED_L = "#FEE2E2"


def new_canvas(w=14, h=8.5):
    fig, ax = plt.subplots(figsize=(w, h), dpi=150)
    ax.set_xlim(0, 100)
    ax.set_ylim(0, 100)
    ax.axis("off")
    return fig, ax


def box(ax, x, y, w, h, text, fc="#FFFFFF", ec=C_SLATE, fs=10, bold=False, tc="#0F172A",
        align="center", lw=1.2, rounded=True, linespacing=1.35):
    style = "round,pad=0.15,rounding_size=0.6" if rounded else "square,pad=0.1"
    patch = FancyBboxPatch((x, y), w, h, boxstyle=style, linewidth=lw,
                           edgecolor=ec, facecolor=fc, mutation_aspect=1)
    ax.add_patch(patch)
    if not text:
        return
    if align == "center":
        ax.text(x + w / 2, y + h / 2, text, ha="center", va="center", fontsize=fs,
                fontweight="bold" if bold else "normal", color=tc, linespacing=linespacing)
    else:
        ax.text(x + 1.2, y + h / 2, text, ha="left", va="center", fontsize=fs,
                fontweight="bold" if bold else "normal", color=tc, linespacing=linespacing)


def arrow(ax, p1, p2, color=C_SLATE, lw=1.6, style="-|>", rad=0.0, ls="-"):
    a = FancyArrowPatch(p1, p2, arrowstyle=style, mutation_scale=13, linewidth=lw,
                        color=color, connectionstyle=f"arc3,rad={rad}", linestyle=ls,
                        shrinkA=2, shrinkB=2)
    ax.add_patch(a)


def save(fig, name):
    path = os.path.join(OUT_DIR, name)
    fig.savefig(path, bbox_inches="tight", facecolor="white", pad_inches=0.12)
    plt.close(fig)
    print("generated:", path)


# ============================================================
# 1) 总体架构图
# ============================================================
def build_architecture():
    fig, ax = new_canvas(14, 9)
    ax.text(50, 97.5, "智能翻译助手（translation-ai-agent）总体架构", ha="center", va="center",
            fontsize=17, fontweight="bold", color=C_BLUE)

    box(ax, 2, 86.5, 96, 7.5,
        "浏览器 / 第三方调用方\nThymeleaf 页面（文本翻译 · 文档翻译 · 对话 · 术语库 · 质量评估 · AI 智能体 · 会员/支付） + REST API / SSE",
        fc=C_BLUE_L, ec=C_BLUE, fs=10.5)

    box(ax, 2, 74, 96, 8,
        "接入层：RequestLoggingFilter → ApiResponseInterceptor → AuthTokenInterceptor（JWT + Redis 会话）\n"
        "ApiResponseAdvice（统一响应包装） / GlobalExceptionHandler（统一异常） → Controller × 12",
        fc="#FFFFFF", ec=C_BLUE, fs=10)

    # 业务服务层（左）
    box(ax, 2, 43, 45, 26, "", fc=C_SLATE_L, ec=C_SLATE, lw=1.4)
    ax.text(24.5, 66.5, "业务服务层", ha="center", va="center", fontsize=12.5, fontweight="bold", color=C_SLATE)
    box(ax, 4, 56.5, 41, 8, "AgentService\n任务创建 · 历史/详情 · 工具清单 · SSE 流式（复用 chatSseExecutor）",
        fc="#FFFFFF", ec=C_BLUE, fs=9.3)
    box(ax, 4, 45, 41, 9.5,
        "既有业务服务\nTranslationService · DocumentTranslationService · ChatTranslationService\n"
        "TerminologyService · QualityAssessmentService · PolishService\nAuthService · PointsService · MembershipService · OrderPaymentService",
        fc="#FFFFFF", ec=C_GRAY, fs=8.8)

    # AI Agent 子系统（右）
    box(ax, 53, 43, 45, 26, "", fc=C_PURPLE_L, ec=C_PURPLE, lw=1.4)
    ax.text(75.5, 66.5, "AI Agent 子系统（本次新增）", ha="center", va="center", fontsize=12.5,
            fontweight="bold", color=C_PURPLE)
    box(ax, 55, 58.5, 41, 6.2, "AgentOrchestrator：规划 → 工具调用 → 观察 → 收敛（≤ maxSteps）",
        fc="#FFFFFF", ec=C_PURPLE, fs=9.2, bold=True)
    box(ax, 55, 50.5, 19.5, 6.6, "DashscopeChatClient\nOpenAI 兼容 + tools\n超时/异常封装", fc="#FFFFFF", ec=C_PURPLE, fs=8.8)
    box(ax, 76.5, 50.5, 19.5, 6.6, "AgentToolRegistry + 7 工具\n翻译/检测/术语检索/新增\n质量评估/润色/点数", fc="#FFFFFF", ec=C_PURPLE, fs=8.8)
    box(ax, 55, 44.5, 19.5, 4.6, "RuleBasedPlanner\n无 Key 规则降级", fc=C_AMBER_L, ec=C_AMBER, fs=8.8)
    box(ax, 76.5, 44.5, 19.5, 4.6, "agent_tasks / agent_steps\n任务与步骤记忆", fc="#FFFFFF", ec=C_PURPLE, fs=8.8)

    # 基础设施
    box(ax, 2, 9, 96, 26, "", fc="#F8FAFC", ec=C_SLATE, lw=1.4)
    ax.text(50, 32.5, "基础设施与外部服务（环境变量注入配置）", ha="center", va="center",
            fontsize=12.5, fontweight="bold", color=C_SLATE)
    infra = [
        ("MySQL 8.0\ntranslation 库\n24 实体 / 25 表", C_BLUE_L, C_BLUE),
        ("Redis\n登录会话\n缓存", "#FEE2E2", "#B91C1C"),
        ("对象存储（S3 兼容）\nRustFS 容器 / MinIO SDK\n原始文档 / 译文", C_GREEN_L, C_GREEN),
        ("RocketMQ（可选）\n订单 30 分钟\n延迟取消", C_AMBER_L, C_AMBER),
        ("OpenAI 兼容端点\n默认 DashScope\n可用环境变量切换模型", C_PURPLE_L, C_PURPLE),
        ("阿里云 MT / 支付\n（可选，失败降级）", C_SLATE_L, C_GRAY),
    ]
    for i, (txt, fc, ec) in enumerate(infra):
        x = 4 + i * 15.7
        box(ax, x, 12, 14.4, 15, txt, fc=fc, ec=ec, fs=8.8)

    arrow(ax, (50, 86.5), (50, 82.2), C_BLUE)
    arrow(ax, (24.5, 74), (24.5, 69.2), C_BLUE)
    arrow(ax, (75.5, 74), (75.5, 69.2), C_BLUE)
    arrow(ax, (47, 56), (53, 56), C_PURPLE, lw=2)
    ax.text(50, 57.2, "工具调用", ha="center", va="bottom", fontsize=8.5, color=C_PURPLE)
    arrow(ax, (24.5, 43), (24.5, 35.2), C_SLATE, ls="--")
    arrow(ax, (75.5, 43), (75.5, 35.2), C_PURPLE, ls="--")
    save(fig, "architecture.png")


# ============================================================
# 2) Agent 编排循环图（重排版，避免重叠）
# ============================================================
def build_agent_loop():
    fig, ax = new_canvas(14, 9.6)
    ax.text(50, 97.5, "AI Agent 编排循环与降级路径（AgentOrchestrator）", ha="center", va="center",
            fontsize=16.5, fontweight="bold", color=C_BLUE)

    # 顶部入口
    box(ax, 27, 88.5, 46, 6, "用户任务（自然语言）→ POST /api/agent/tasks 或 GET /api/agent/stream",
        fc=C_BLUE_L, ec=C_BLUE, fs=9.6)
    arrow(ax, (50, 88.5), (50, 84.3), C_BLUE)

    box(ax, 18, 76, 64, 8, "AgentServiceImpl 创建任务（agent_tasks: RUNNING）\n"
                             "服务端构造 AgentContext（userId/sessionId/taskId）· 加载同会话历史窗口（默认 10 条）\n"
                             "构建系统 Prompt（角色 + 工具清单 + 规则）+ 历史 + 当前用户消息",
        fc="#FFFFFF", ec=C_SLATE, fs=8.8)
    arrow(ax, (50, 76), (50, 72.2), C_SLATE)

    # 决策
    box(ax, 33, 65.3, 34, 6, "是否已配置 DASHSCOPE_API_KEY？", fc=C_AMBER_L, ec=C_AMBER, fs=10, bold=True)

    # ---------- 左：规则降级路径 ----------
    box(ax, 2, 30, 28, 35,
        "规则降级路径\n（无 Key / 模型异常且尚无观察结果）\n\n"
        "RuleBasedPlanner.plan(ctx, message)\n"
        "关键词意图路由：\n"
        "· 检测语言 / 术语检索 / 点数查询\n"
        "· 默认：translate_text → assess_quality\n"
        "  （如含“润色”再追加 polish_text）\n"
        "抽取文本与目标语言\n"
        "解析 {{tool.field}} 占位符\n"
        "依次执行工具并落库\n"
        "PLAN / TOOL_CALL / TOOL_RESULT\n"
        "模板生成最终答复（fallback=true）",
        fc=C_AMBER_L, ec=C_AMBER, fs=8.3, linespacing=1.3)
    arrow(ax, (33, 68.3), (30, 56), C_AMBER, rad=0.0)
    ax.text(31.6, 69.6, "否 / 异常", color=C_AMBER, fontsize=8.4, ha="center")

    # ---------- 右：LLM 路径 ----------
    arrow(ax, (67, 68.3), (67, 62.8), C_PURPLE)
    ax.text(68.2, 65.4, "是", color=C_PURPLE, fontsize=9, fontweight="bold")

    box(ax, 40, 53.5, 57, 9,
        "LLM function calling 循环（最多 maxSteps = 6 次）\n"
        "DashscopeChatClient.chat(messages, tools) → 解析 content / tool_calls / usage\n"
        "系统 Prompt 约束：事实性结果必须调用工具、不得编造、最终用中文总结",
        fc=C_PURPLE_L, ec=C_PURPLE, fs=9.1)
    arrow(ax, (68.5, 53.5), (68.5, 49.8), C_PURPLE)

    box(ax, 54, 43.3, 29, 6, "模型返回 tool_calls？", fc=C_AMBER_L, ec=C_AMBER, fs=10, bold=True)

    # 否 → 最终答复
    box(ax, 86, 41.2, 12.2, 10.4, "否：得到\n最终答复\n保存 FINAL\nCOMPLETED\n返回 content",
        fc=C_GREEN_L, ec=C_GREEN, fs=8.2)
    arrow(ax, (83, 46.3), (86, 46.3), C_GREEN)
    ax.text(84.5, 47.4, "否", color=C_GREEN, fontsize=8.5, ha="center")

    # 是 → 工具执行
    box(ax, 40, 27, 45, 11.5,
        "是：逐个执行工具（7 个），复用既有 Service\n"
        "translate_text · detect_language · search_terminology · add_terminology\n"
        "assess_quality · polish_text · get_points\n"
        "每步保存 PLAN / TOOL_CALL / TOOL_RESULT；工具结果 JSON 作为 role=tool 消息回填模型\n"
        "单个工具异常或非法 JSON 参数 → 记录 FAILED 步骤并回填 {\"error\": ...}，模型可继续恢复",
        fc="#FFFFFF", ec=C_PURPLE, fs=8.3, linespacing=1.32)
    arrow(ax, (68.5, 43.3), (68.5, 38.8), C_PURPLE)
    ax.text(69.7, 41.2, "是", color=C_PURPLE, fontsize=9, fontweight="bold")

    # 循环回 LLM（从工具框左侧向上）
    arrow(ax, (40, 36), (38.6, 58), C_PURPLE, rad=-0.25, lw=1.8)
    ax.text(37.2, 47, "工具结果回填\n下一轮推理", color=C_PURPLE, fontsize=8.3, ha="center", va="center")

    # 超过步数 → FAILED
    box(ax, 86, 27, 12.2, 11.5, "循环耗尽\n超过最大步数\n\n任务 FAILED\n记录 ERROR 步骤",
        fc=C_RED_L, ec=C_RED, fs=8.3)
    arrow(ax, (85, 33.5), (86, 33.5), C_RED, ls="--")
    ax.text(84.2, 36.8, "超限", color=C_RED, fontsize=7.8, ha="center")

    # ---------- 底部：记忆与可观测 ----------
    box(ax, 2, 2.5, 96, 17.5, "", fc=C_SLATE_L, ec=C_SLATE)
    ax.text(50, 17.6, "记忆与可观测（步骤即时落库）", ha="center", va="center",
            fontsize=11.5, fontweight="bold", color=C_SLATE)
    box(ax, 4.5, 4.2, 28, 10.5,
        "agent_tasks\n状态 · planSummary · finalAnswer\nusedTools · model · fallback\ntotalTokens · durationMs · errorMessage",
        fc="#FFFFFF", ec=C_BLUE, fs=8.1)
    box(ax, 35.5, 4.2, 28, 10.5,
        "agent_steps\nPLAN · TOOL_CALL · TOOL_RESULT\nFINAL · ERROR（按 step_order）\n工具名 · 入出参(截断) · 耗时 · 状态",
        fc="#FFFFFF", ec=C_BLUE, fs=8.1)
    box(ax, 66.5, 4.2, 29, 10.5,
        "展示与追踪\n/api/agent/tasks 历史与详情\n/api/agent/stream SSE 事件\n/agent 页面步骤时间线",
        fc="#FFFFFF", ec=C_PURPLE, fs=8.1)
    arrow(ax, (62.5, 27), (62.5, 20.4), C_GRAY, ls="--")
    arrow(ax, (16, 30), (16, 20.4), C_GRAY, ls="--")
    save(fig, "agent-loop.png")


# ============================================================
# 3) Docker / 华为云部署拓扑
# ============================================================
def build_deployment():
    fig, ax = new_canvas(14, 8.5)
    ax.text(50, 97, "容器化与华为云部署拓扑（Docker Compose + 华为云 ECS）", ha="center", va="center",
            fontsize=17, fontweight="bold", color=C_BLUE)

    box(ax, 33, 85, 34, 6.2, "浏览器 / 手机\nhttp://<ECS 公网 IP>:7002", fc=C_BLUE_L, ec=C_BLUE, fs=10, bold=True)

    box(ax, 4, 25, 78, 56, "", fc="#F8FAFC", ec=C_BLUE, lw=1.8)
    ax.text(8, 77.2, "华为云 · 弹性云服务器 ECS（Ubuntu 22.04 / EulerOS 3.0 / 建议 2C4G / 绑定 EIP）",
            fontsize=12, fontweight="bold", color=C_BLUE)
    box(ax, 7, 68.5, 72, 5.2, "安全组（入方向）：TCP 22（SSH，限定来源 IP）· TCP 7002（应用）· TCP 9001（可选，对象存储控制台）",
        fc="#FFFBEB", ec=C_AMBER, fs=9)
    arrow(ax, (50, 85), (50, 81.6), C_BLUE)

    box(ax, 7, 29, 72, 37, "", fc="#FFFFFF", ec=C_PURPLE, lw=1.4)
    ax.text(11, 63.2, "Docker Engine + Docker Compose（docker-compose.yml，默认 bridge 网络）", fontsize=10.8,
            fontweight="bold", color=C_PURPLE)
    arrow(ax, (50, 68.5), (50, 65.6), C_AMBER)

    box(ax, 9.5, 44, 36, 15,
        "app 容器：translation-ai-agent:1.0.0\n端口 7002 · 非 root(appuser) · prod profile\n多阶段构建：maven:3.9-eclipse-temurin-21\n→ eclipse-temurin:21-jre\nHEALTHCHECK → /actuator/health（UP）",
        fc=C_PURPLE_L, ec=C_PURPLE, fs=8.8)
    box(ax, 48.5, 44, 28, 15,
        "mysql 容器：mysql:8.0\n首次自动执行挂载 SQL：\n01_create_tables → 02_init_data\n→ 03_create_indexes → 04_agent_tables\n数据卷 mysql-data",
        fc=C_BLUE_L, ec=C_BLUE, fs=8.8)
    box(ax, 9.5, 31, 21, 10.5, "redis 容器：redis:7-alpine\nAOF 持久化 · 健康检查\n数据卷 redis-data", fc="#FEE2E2", ec="#B91C1C", fs=8.6)
    box(ax, 33, 31, 22, 10.5, "minio 容器：rustfs/rustfs\n9000 S3 API / 9001 控制台\n数据卷 minio-data（S3 兼容）", fc=C_GREEN_L, ec=C_GREEN, fs=8.3)
    box(ax, 57.5, 31, 19, 10.5, "应用日志卷\napp-logs → /app/logs\n.env 注入密钥/配置", fc=C_SLATE_L, ec=C_SLATE, fs=8.6)

    # 外部可选
    box(ax, 85, 64, 13.5, 14, "容器镜像服务\nSWR（可选）\n\n镜像推送/拉取\ndocker push/pull", fc=C_AMBER_L, ec=C_AMBER, fs=8.6)
    arrow(ax, (82, 60), (85, 67), C_AMBER, ls="--")
    ax.text(82.5, 63.2, "可选", fontsize=8.2, color=C_AMBER)
    box(ax, 85, 33, 13.5, 17, "OpenAI 兼容端点\n默认 DashScope\n（可选）\n\nqwen3-max /\n可配模型\n\n无 Key 时\n规则降级", fc=C_PURPLE_L, ec=C_PURPLE, fs=8.0)
    arrow(ax, (81, 50), (85, 45), C_PURPLE, ls="--")

    box(ax, 4, 3, 94.5, 17,
        "部署流程：① 创建 ECS + 绑定 EIP  ② 安全组放行 22 / 7002  ③ 安装 Docker 与 Compose 插件  ④ 上传代码/克隆仓库并配置 .env\n"
        "                ⑤ docker compose up -d --build  ⑥ 校验 /actuator/health 与 /agent 页面\n"
        "配置外置：MYSQL_ROOT_PASSWORD · MINIO_ACCESS_KEY/SECRET_KEY · JWT_SECRET · DASHSCOPE_API_KEY/BASE_URL/MODEL（可选）· APP_PORT/APP_BASE_URL · JAVA_OPTS\n"
        "本地/VMware 与华为云 ECS 使用同一套 Dockerfile + docker-compose.yml；SWR 与外部大模型端点为可选项，不改变核心部署拓扑",
        fc="#F1F5F9", ec=C_SLATE, fs=8.8, align="left", linespacing=1.5)
    save(fig, "deployment.png")


# ============================================================
# 4) Agent 数据表 ER 图（重排版）
# ============================================================
def build_agent_er():
    fig, ax = new_canvas(14, 8.6)
    ax.text(50, 96.5, "AI Agent 数据模型（agent_tasks / agent_steps）", ha="center", va="center",
            fontsize=17, fontweight="bold", color=C_BLUE)

    # users
    box(ax, 1, 50, 16, 24, "", fc=C_SLATE_L, ec=C_SLATE)
    ax.text(9, 71.2, "users（既有）", ha="center", fontsize=10.5, fontweight="bold", color=C_SLATE)
    ax.text(2.2, 60.5, "id  BIGINT PK\nusername\nphone\nstatus\nrole\n…", fontsize=8.4, va="center",
            linespacing=1.45, color="#0F172A")

    # agent_tasks
    box(ax, 21, 24, 38, 66, "", fc=C_BLUE_L, ec=C_BLUE, lw=1.6)
    ax.text(40, 86.6, "agent_tasks  任务表", ha="center", fontsize=12.5, fontweight="bold", color=C_BLUE)
    ax.plot([22.5, 57.5], [84.2, 84.2], color=C_BLUE, lw=1)
    task_fields = (
        "id            BIGINT  PK, AUTO_INCREMENT\n"
        "session_id    VARCHAR(64)  NOT NULL\n"
        "user_id       BIGINT  NOT NULL\n"
        "title         VARCHAR(200)\n"
        "prompt        LONGTEXT  NOT NULL\n"
        "status        VARCHAR(20)\n"
        "              RUNNING / COMPLETED / FAILED\n"
        "plan_summary  TEXT\n"
        "final_answer  LONGTEXT\n"
        "steps_count   INT\n"
        "used_tools    VARCHAR(500)\n"
        "model         VARCHAR(100)\n"
        "fallback      TINYINT(1)\n"
        "total_tokens  INT\n"
        "duration_ms   BIGINT\n"
        "error_message TEXT\n"
        "created_at    DATETIME\n"
        "completed_at  DATETIME"
    )
    ax.text(22.6, 82.2, task_fields, fontsize=8.0, va="top", family="monospace", linespacing=1.32, color="#0F172A")
    ax.text(22.6, 38.8,
            "索引：\n"
            "  idx_agent_tasks_user_created (user_id, created_at)\n"
            "  idx_agent_tasks_session (user_id, session_id)\n"
            "用户归属校验：findByIdAndUserId(id, userId)",
            fontsize=7.7, va="top", color=C_GRAY, linespacing=1.45)

    # agent_steps
    box(ax, 63, 24, 36, 66, "", fc=C_PURPLE_L, ec=C_PURPLE, lw=1.6)
    ax.text(81, 86.6, "agent_steps  步骤表", ha="center", fontsize=12.5, fontweight="bold", color=C_PURPLE)
    ax.plot([64.5, 97.5], [84.2, 84.2], color=C_PURPLE, lw=1)
    step_fields = (
        "id           BIGINT  PK AI\n"
        "task_id      BIGINT  NOT NULL\n"
        "step_order   INT  NOT NULL\n"
        "step_type    VARCHAR(20)\n"
        "tool_name    VARCHAR(100)\n"
        "tool_input   LONGTEXT (JSON)\n"
        "tool_output  LONGTEXT (JSON)\n"
        "content      LONGTEXT\n"
        "status       VARCHAR(20)\n"
        "duration_ms  BIGINT\n"
        "created_at   DATETIME"
    )
    ax.text(64.6, 82.2, step_fields, fontsize=8.0, va="top", family="monospace", linespacing=1.36, color="#0F172A")
    ax.text(64.6, 47.5,
            "step_type 取值：\n"
            "  PLAN / TOOL_CALL / TOOL_RESULT / FINAL / ERROR\n"
            "status 取值：SUCCESS / FAILED\n\n"
            "外键：fk_agent_steps_task_id\n"
            "  task_id → agent_tasks(id) ON DELETE CASCADE\n"
            "索引：idx_agent_steps_task_order\n"
            "  (task_id, step_order)",
            fontsize=7.7, va="top", color=C_GRAY, linespacing=1.5)

    # 关系
    arrow(ax, (17, 62), (21, 62), C_SLATE, style="-", lw=1.4)
    ax.text(19, 63.6, "1 : N", fontsize=8.0, ha="center", color=C_SLATE)
    ax.text(19, 56.5, "逻辑关联\n(user_id)", fontsize=6.6, ha="center", color=C_GRAY, linespacing=1.2)
    arrow(ax, (59, 62), (63, 62), C_PURPLE, style="-", lw=1.8)
    ax.text(61, 63.8, "1 : N", fontsize=8.2, ha="center", fontweight="bold", color=C_PURPLE)
    ax.text(61, 57.5, "物理外键", fontsize=6.8, ha="center", color=C_GRAY)

    # 设计要点
    box(ax, 21, 2, 78, 19,
        "设计要点：\n"
        "· 任务表保存执行汇总（规划摘要、最终答复、工具清单、模型、Token、耗时、降级标记、错误信息），支持按用户分页查询\n"
        "  与归属校验（findByUserIdOrderByCreatedAtDesc / findByIdAndUserId）；history-window 默认 10 条用于多轮记忆。\n"
        "· 步骤表按 step_order 保存时间线：PLAN → TOOL_CALL → TOOL_RESULT → FINAL / ERROR；工具入出参按 max-tool-result-chars\n"
        "  （默认 4000 字符）截断；单步记录失败不影响主任务流程。\n"
        "· 脚本：database/04_agent_tables.sql；JPA 实体 AgentTask / AgentStep + ddl-auto=update 可自动补齐表结构。",
        fc="#FFFFFF", ec=C_SLATE, fs=8.1, align="left", linespacing=1.5)
    save(fig, "agent-er.png")


if __name__ == "__main__":
    build_architecture()
    build_agent_loop()
    build_deployment()
    build_agent_er()
    print("all diagrams generated in", OUT_DIR)
