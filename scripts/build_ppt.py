# -*- coding: utf-8 -*-
"""生成课程汇报 PPT：deliverables/软件体系结构大作业汇报.pptx（18 页，含讲解备注）。

依赖：python-pptx、Pillow
"""
import os
import re

from lxml import etree
from PIL import Image
from pptx import Presentation
from pptx.dml.color import RGBColor
from pptx.enum.shapes import MSO_SHAPE
from pptx.enum.text import MSO_ANCHOR, PP_ALIGN
from pptx.oxml.ns import qn
from pptx.util import Emu, Inches, Pt

BASE_DIR = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DELIV = os.path.join(BASE_DIR, "deliverables")
DIAG = os.path.join(DELIV, "assets", "diagrams")
SHOT = os.path.join(DELIV, "assets", "screenshots")
OUT_PPTX = os.path.join(DELIV, "软件体系结构大作业汇报.pptx")

FONT = "微软雅黑"
NAVY = "1E3A8A"
BLUE = "2563EB"
SKY = "EFF6FF"
SKY_LINE = "BFDBFE"
PURPLE = "6D28D9"
PURPLE_L = "F5F3FF"
GREEN = "047857"
GREEN_L = "ECFDF5"
AMBER = "B45309"
AMBER_L = "FFFBEB"
SLATE = "1E293B"
GRAY = "64748B"
LIGHT = "F1F5F9"
WHITE = "FFFFFF"
RED = "B91C1C"
RED_L = "FEF2F2"

SW = Inches(13.333)
SH = Inches(7.5)
FOOTER = "软件体系结构小组大作业 · 智能翻译助手（translation-ai-agent）"


def rgb(h):
    return RGBColor.from_string(h)


def style_run(run, size=16, bold=False, color=SLATE, font=FONT, italic=False):
    run.font.size = Pt(size)
    run.font.bold = bold
    run.font.italic = italic
    run.font.color.rgb = rgb(color)
    run.font.name = font
    rPr = run._r.get_or_add_rPr()
    ea = rPr.find(qn("a:ea"))
    if ea is None:
        ea = etree.SubElement(rPr, qn("a:ea"))
    ea.set("typeface", font)


def add_rect(slide, x, y, w, h, fill, line=None, line_w=1.0, shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=None):
    shp = slide.shapes.add_shape(shape, x, y, w, h)
    shp.fill.solid()
    shp.fill.fore_color.rgb = rgb(fill)
    if line:
        shp.line.color.rgb = rgb(line)
        shp.line.width = Pt(line_w)
    else:
        shp.line.fill.background()
    shp.shadow.inherit = False
    if radius is not None and shape == MSO_SHAPE.ROUNDED_RECTANGLE:
        try:
            shp.adjustments[0] = radius
        except Exception:
            pass
    shp.text_frame.text = ""
    return shp


def add_text(slide, x, y, w, h, text, size=16, bold=False, color=SLATE, align=PP_ALIGN.LEFT,
             anchor=MSO_ANCHOR.TOP, line_spacing=1.15, font=FONT):
    tb = slide.shapes.add_textbox(x, y, w, h)
    tf = tb.text_frame
    tf.word_wrap = True
    tf.vertical_anchor = anchor
    tf.margin_left = Inches(0.04)
    tf.margin_right = Inches(0.04)
    tf.margin_top = Inches(0.02)
    tf.margin_bottom = Inches(0.02)
    lines = text.split("\n")
    for i, line in enumerate(lines):
        p = tf.paragraphs[0] if i == 0 else tf.add_paragraph()
        p.alignment = align
        p.line_spacing = line_spacing
        r = p.add_run()
        r.text = line
        style_run(r, size=size, bold=bold, color=color, font=font)
    return tb


def add_inline_runs(paragraph, text, size, color=SLATE, base_bold=False):
    """支持 **加粗** 与 `代码` 的简易行内格式"""
    parts = re.split(r"(\*\*.+?\*\*|`[^`]+`)", text)
    for part in parts:
        if not part:
            continue
        if part.startswith("**") and part.endswith("**") and len(part) > 4:
            r = paragraph.add_run(); r.text = part[2:-2]
            style_run(r, size=size, bold=True, color=NAVY)
        elif part.startswith("`") and part.endswith("`") and len(part) > 2:
            r = paragraph.add_run(); r.text = part[1:-1]
            style_run(r, size=size - 1.5, bold=False, color=BLUE, font="Consolas")
        else:
            r = paragraph.add_run(); r.text = part
            style_run(r, size=size, bold=base_bold, color=color)


def add_bullets(slide, items, x, y, w, h, size=15, color=SLATE, space_after=7, line_spacing=1.18):
    """items: 字符串 或 (level, 字符串)；level 0 一级(▪)，1 二级(–)，2 三级(·)"""
    tb = slide.shapes.add_textbox(x, y, w, h)
    tf = tb.text_frame
    tf.word_wrap = True
    tf.margin_left = Inches(0.02)
    tf.margin_right = Inches(0.02)
    tf.margin_top = Inches(0.02)
    tf.margin_bottom = Inches(0.02)
    first = True
    for item in items:
        if isinstance(item, tuple):
            level, text = item
        else:
            level, text = 0, item
        p = tf.paragraphs[0] if first else tf.add_paragraph()
        first = False
        p.space_after = Pt(space_after if level == 0 else max(2, space_after - 2))
        p.line_spacing = line_spacing
        p.level = 0
        bullet = {0: "▪ ", 1: "– ", 2: "· "}.get(level, "· ")
        prefix = ("        " * level) + bullet
        r = p.add_run(); r.text = prefix
        style_run(r, size=size - (1 if level > 0 else 0), bold=(level == 0), color=BLUE if level == 0 else GRAY)
        add_inline_runs(p, text, size=size - (1.5 if level > 0 else 0), color=color if level == 0 else "475569")
    return tb


def new_slide(prs, page_no=None, title=None, subtitle=None):
    slide = prs.slides.add_slide(prs.slide_layouts[6])  # blank
    # 顶部装饰条
    add_rect(slide, 0, 0, SW, Inches(0.12), NAVY, shape=MSO_SHAPE.RECTANGLE)
    add_rect(slide, 0, Inches(0.12), Inches(2.2), Inches(0.05), BLUE, shape=MSO_SHAPE.RECTANGLE)
    if title:
        add_text(slide, Inches(0.55), Inches(0.32), Inches(12.2), Inches(0.62), title, size=25, bold=True, color=NAVY)
        if subtitle:
            add_text(slide, Inches(0.57), Inches(0.92), Inches(12.2), Inches(0.35), subtitle, size=12, color=GRAY)
        add_rect(slide, Inches(0.55), Inches(1.28), Inches(12.23), Inches(0.018), "DBEAFE", shape=MSO_SHAPE.RECTANGLE)
    # 页脚
    add_text(slide, Inches(0.55), Inches(7.1), Inches(9.5), Inches(0.28), FOOTER, size=9, color=GRAY)
    if page_no is not None:
        add_text(slide, Inches(11.9), Inches(7.1), Inches(0.9), Inches(0.28), "%02d / 18" % page_no,
                 size=9, color=GRAY, align=PP_ALIGN.RIGHT)
    return slide


def add_notes(slide, text):
    slide.notes_slide.notes_text_frame.text = text


def add_image_fit(slide, path, x, y, max_w, max_h, border=True):
    if not os.path.exists(path):
        add_text(slide, x, y, max_w, Inches(0.5), "【图片缺失：%s】" % os.path.basename(path), size=12, color=RED)
        return None
    with Image.open(path) as im:
        iw, ih = im.size
    ratio = iw / float(ih)
    w = int(max_w)
    h = int(w / ratio)
    if h > max_h:
        h = int(max_h)
        w = int(h * ratio)
    left = int(x + (max_w - w) / 2)
    top = int(y + (max_h - h) / 2)
    pic = slide.shapes.add_picture(path, left, top, width=w, height=h)
    if border:
        pic.line.color.rgb = rgb("CBD5E1")
        pic.line.width = Pt(0.75)
    return pic


def add_table(slide, data, x, y, w, col_widths=None, header_fill=NAVY, header_color=WHITE,
              font_size=11, row_h=Inches(0.38), header_h=Inches(0.42), first_col_bold=False):
    rows, cols = len(data), len(data[0])
    total_h = header_h + row_h * (rows - 1)
    shape = slide.shapes.add_table(rows, cols, x, y, w, total_h)
    table = shape.table
    table.first_row = True
    table.horz_banding = True
    if col_widths:
        total = sum(col_widths)
        for i, cw in enumerate(col_widths):
            table.columns[i].width = Emu(int(w * cw / total))
    table.rows[0].height = header_h
    for r in range(1, rows):
        table.rows[r].height = row_h
    for r, row in enumerate(data):
        for c, val in enumerate(row):
            cell = table.cell(r, c)
            cell.margin_left = Inches(0.06)
            cell.margin_right = Inches(0.05)
            cell.margin_top = Inches(0.02)
            cell.margin_bottom = Inches(0.02)
            cell.vertical_anchor = MSO_ANCHOR.MIDDLE
            cell.fill.solid()
            if r == 0:
                cell.fill.fore_color.rgb = rgb(header_fill)
            else:
                cell.fill.fore_color.rgb = rgb(WHITE if r % 2 == 1 else "F8FAFC")
            tf = cell.text_frame
            tf.word_wrap = True
            p = tf.paragraphs[0]
            p.alignment = PP_ALIGN.LEFT
            txt = str(val)
            if r == 0:
                r0 = p.add_run(); r0.text = txt
                style_run(r0, size=font_size, bold=True, color=header_color)
            else:
                add_inline_runs(p, txt, size=font_size, color=SLATE,
                                base_bold=(first_col_bold and c == 0))
    return shape


def kpi_card(slide, x, y, w, h, number, label, color=BLUE, fill=SKY):
    add_rect(slide, x, y, w, h, fill, line="DBEAFE", shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.12)
    add_text(slide, x, y + Inches(0.12), w, Inches(0.55), number, size=26, bold=True, color=color, align=PP_ALIGN.CENTER)
    add_text(slide, x, y + Inches(0.72), w, Inches(0.35), label, size=11.5, color=GRAY, align=PP_ALIGN.CENTER)


def card(slide, x, y, w, h, title, items, title_color=NAVY, fill=WHITE, border=SKY_LINE, size=12.5, title_size=14.5):
    add_rect(slide, x, y, w, h, fill, line=border, shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.06)
    add_rect(slide, x, y, w, Inches(0.46), title_color, shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.12)
    add_rect(slide, x, y + Inches(0.28), w, Inches(0.2), title_color, shape=MSO_SHAPE.RECTANGLE)
    add_text(slide, x + Inches(0.15), y + Inches(0.06), w - Inches(0.3), Inches(0.36), title,
             size=title_size, bold=True, color=WHITE)
    add_bullets(slide, items, x + Inches(0.12), y + Inches(0.58), w - Inches(0.24), h - Inches(0.64),
                size=size, space_after=5)


def build():
    prs = Presentation()
    prs.slide_width = SW
    prs.slide_height = SH

    # ---------------- Slide 1 封面 ----------------
    s = prs.slides.add_slide(prs.slide_layouts[6])
    add_rect(s, 0, 0, SW, SH, NAVY, shape=MSO_SHAPE.RECTANGLE)
    add_rect(s, 0, 0, Inches(0.35), SH, PURPLE, shape=MSO_SHAPE.RECTANGLE)
    add_rect(s, Inches(0.95), Inches(2.05), Inches(1.3), Inches(0.07), "93C5FD", shape=MSO_SHAPE.RECTANGLE)
    add_text(s, Inches(0.95), Inches(2.25), Inches(11.6), Inches(1.1), "智能翻译助手（translation-ai-agent）",
             size=40, bold=True, color=WHITE)
    add_text(s, Inches(0.95), Inches(3.45), Inches(11.6), Inches(0.7),
             "基于 AI Agent 与大模型的翻译应用系统 —— 需求 · 架构 · Agent 设计 · 封装 · 部署",
             size=20, color="DBEAFE")
    add_text(s, Inches(0.95), Inches(4.7), Inches(11.4), Inches(1.2),
             "软件体系结构 · 小组大作业\n第【待填】小组 · 成员：【待填：姓名 / 学号】\n2026 年 12 月 · 北京理工大学计算机学院",
             size=15, color="BFDBFE", line_spacing=1.45)
    add_text(s, Inches(0.95), Inches(6.55), Inches(11.4), Inches(0.4),
             "汇报重点：AI Agent / LLM 关键技术的设计、封装与部署", size=12.5, color="93C5FD")
    add_notes(s, "各位老师、同学好，我们小组的选题是“基于 AI Agent、大模型相关的应用系统开发”。"
                 "我们用自研的翻译 Agent 把大模型、工具调用和既有翻译平台结合起来，下面从选题、架构、Agent 设计、封装、部署与评估几个方面汇报。")

    # ---------------- Slide 2 目录 ----------------
    s = new_slide(prs, 2, "汇报目录", "20 分钟 · 重点：AI Agent / LLM 的设计、封装、部署")
    toc = [
        ("01", "选题背景与需求分析", "场景 · 角色 · 功能/非功能需求 · 验收标准"),
        ("02", "系统架构与 AI Agent 设计", "分层架构 · 编排循环 · 7 个工具 · 任务/步骤数据模型"),
        ("03", "LLM 封装、降级与可观测", "统一客户端 · function calling · 规则降级 · Actuator · 步骤追踪"),
        ("04", "体系结构分析与评估", "场景法 + 轻量 ATAM · 敏感点/权衡点/风险 · 实测证据"),
        ("05", "容器化、云端部署与总结", "Dockerfile/Compose · 华为云 ECS · 测试 · 演示与展望"),
    ]
    for idx, (no, title, desc) in enumerate(toc):
        y = Inches(1.65 + idx * 1.02)
        add_rect(s, Inches(0.75), y, Inches(11.8), Inches(0.84), WHITE, line="DBEAFE",
                 shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.12)
        add_rect(s, Inches(0.75), y, Inches(0.95), Inches(0.84), NAVY if idx % 2 == 0 else PURPLE,
                 shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.12)
        add_text(s, Inches(0.75), y + Inches(0.17), Inches(0.95), Inches(0.5), no, size=21, bold=True,
                 color=WHITE, align=PP_ALIGN.CENTER)
        add_text(s, Inches(1.9), y + Inches(0.1), Inches(4.6), Inches(0.42), title, size=16.5, bold=True, color=SLATE)
        add_text(s, Inches(6.45), y + Inches(0.2), Inches(5.95), Inches(0.42), desc, size=11.5, color=GRAY)
    add_notes(s, "20 分钟汇报分五个部分，重点放在 Agent 的设计、封装和部署。")

    # ---------------- Slide 3 背景/目标/范围 ----------------
    s = new_slide(prs, 3, "选题背景、目标与范围", "AI Agent、大模型相关应用系统开发（PDF 任务一，+5%）")
    card(s, Inches(0.55), Inches(1.55), Inches(4.0), Inches(4.95), "背景与痛点", [
        "传统机器翻译：单次接口，缺规划、缺工具协作、缺过程追踪",
        "直接调用 LLM：缺业务工具、缺记忆/审计、缺工程化",
        "翻译任务天然多步骤：语言检测 → 翻译 → 术语 → 质量评估 → 润色",
        "课程考核重点：Agent/LLM 关键技术的设计、封装、部署",
    ], size=12.5)
    card(s, Inches(4.7), Inches(1.55), Inches(4.0), Inches(4.95), "建设目标", [
        "可规划、会调用工具、可追踪的翻译 Agent",
        "复用既有翻译/文档/对话/术语/质量评估/支付能力",
        "无 API Key 时规则降级，演示不依赖外网",
        "Docker Compose 一键容器化 + 华为云 ECS 已实测部署（2026-12-25）",
        "完整课程交付文档 + 测试证据 + PPT/录屏脚本",
    ], title_color=PURPLE, fill=PURPLE_L, border="DDD6FE", size=12.5)
    card(s, Inches(8.85), Inches(1.55), Inches(3.93), Inches(4.95), "范围与边界", [
        "三选一：明确做“AI Agent 应用”，不混做微服务/Serverless",
        "新增 Agent 子系统与 2 张表，不改既有核心业务逻辑",
        "云端只做 ECS + Docker Compose（SWR 可选）",
        "不接真实短信/支付回调；不深度适配云托管中间件",
        "不伪造截图/录屏：页面实测截图已采集，VM/控制台截图由小组实操补充",
    ], title_color=GREEN, fill=GREEN_L, border="A7F3D0", size=12.5)
    add_rect(s, Inches(0.55), Inches(6.65), Inches(12.23), Inches(0.34), SKY, line=None)
    add_text(s, Inches(0.7), Inches(6.69), Inches(12.0), Inches(0.3),
             "一句话：不是“接了一个大模型”，而是把翻译业务流程封装成可规划、可执行、可追踪、可降级的 AI Agent 系统。",
             size=11.5, bold=True, color=NAVY)
    add_notes(s, "我们的目标不是简单调用大模型，而是让系统能把用户任务拆成多步工具调用，并把每一步记录、展示、可降级。")

    # ---------------- Slide 4 团队分工 ----------------
    s = new_slide(prs, 4, "团队分工与协作", "3~5 人 · Git 协作 · 每阶段可验证交付")
    data = [
        ["角色", "成员", "主要负责内容", "关键产出"],
        ["组长 / 架构师", "【待填】", "项目协调；总体架构与 ADR；Agent 编排/工具核心设计与评审；答辩主讲", "架构/CLAUDE 文档、Agent 核心、PPT"],
        ["后端开发", "【待填】", "工具集、统一 LLM 客户端、接口、单测、数据表与 SQL 修复", "service/agent、AgentController、04_agent_tables.sql"],
        ["后端 + 前端", "【待填】", "Agent 页面 agent.html、导航入口、SSE、本地接口/UI 冒烟与截图", "/agent 页面、SSE、本地冒烟与截图"],
        ["运维 / 部署", "【待填】", "Dockerfile、Compose、prod profile；镜像构建与华为云 ECS 部署（ECS 实测已完成）", "Docker/Compose、ECS 实测记录、VM/控制台截图"],
        ["测试 + 文档/演示", "【待填】", "测试回归、需求/设计/评估文档、Word/PPTX 生成、15 分钟录屏与答辩材料", "35 个测试通过、10 份文档、PPTX、录屏"],
    ]
    add_table(s, data, Inches(0.55), Inches(1.55), Inches(12.23), col_widths=[1.5, 1.0, 5.6, 4.1],
              font_size=11, row_h=Inches(0.74), header_h=Inches(0.42), first_col_bold=True)
    add_rect(s, Inches(0.55), Inches(6.0), Inches(12.23), Inches(0.82), LIGHT, line=None)
    add_text(s, Inches(0.72), Inches(6.12), Inches(11.9), Inches(0.62),
             "协作约定：统一 Git 仓库（main 分支）· 不提交密钥与真实数据导出 · 每阶段以 `mvn test` / 冒烟 / 配置校验 作为质量门禁\n"
             "过程记录：docs/reppit/assignment-agent-upgrade/（research.md → proposal.md → plan.md → 最终验证证据）",
             size=11.2, color=SLATE, line_spacing=1.35)
    add_notes(s, "项目由【人数】人完成，分工覆盖后端 Agent、前端页面、容器化与云端、文档与汇报；"
                 "所有阶段都留下了可复现的验证证据（研究-方案-计划与测试记录）。")

    # ---------------- Slide 5 需求分析 ----------------
    s = new_slide(prs, 5, "需求分析：用户、场景与质量属性", "以“任务闭环 + 可降级 + 可部署”为主线")
    card(s, Inches(0.55), Inches(1.55), Inches(6.0), Inches(2.45), "用户角色", [
        "注册用户：用自然语言完成翻译/术语/质量/润色任务，查看历史与步骤",
        "开发者 / 评审者：查看架构、源码、接口、Agent 设计与评估过程",
        "运维人员：Docker/ECS 部署、配置、健康检查与日志管理",
    ], size=12)
    card(s, Inches(6.75), Inches(1.55), Inches(6.03), Inches(2.45), "核心 Agent 场景", [
        "一句话完成“翻译 + 质量评估” → 规划 → 工具调用 → 汇总",
        "翻译 + 润色成正式风格；语言检测；术语检索/新增；点数查询",
        "无 DASHSCOPE_API_KEY / 模型异常 → 规则降级仍可完整演示",
    ], title_color=PURPLE, fill=PURPLE_L, border="DDD6FE", size=12)
    # 非功能需求 chips
    add_text(s, Inches(0.55), Inches(4.15), Inches(6.0), Inches(0.35), "非功能需求（NFR）", size=14, bold=True, color=NAVY)
    nfrs = [
        ("可用性/降级", "无 Key 规则规划；质量启发式；支付/短信 Mock 降级"),
        ("安全隔离", "JWT+Redis 会话；任务/术语按用户隔离；密钥环境变量化"),
        ("可测试", "35 个单测离线通过；Mock LLM/Repository + 假工具"),
        ("可部署", "多阶段镜像 + Compose 4 服务 + 健康检查 + prod profile"),
        ("可观测", "agent_tasks/agent_steps 步骤落库；Actuator/Prometheus"),
        ("性能/成本", "maxSteps=6；工具结果截断 4000 字符；历史窗口 10"),
    ]
    for idx, (t, d) in enumerate(nfrs):
        col = idx % 2
        row = idx // 2
        x = Inches(0.55 + col * 3.02)
        y = Inches(4.55 + row * 0.8)
        add_rect(s, x, y, Inches(2.92), Inches(0.7), WHITE, line="DBEAFE", shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.1)
        add_text(s, x + Inches(0.1), y + Inches(0.04), Inches(2.75), Inches(0.28), t, size=11.5, bold=True, color=BLUE)
        add_text(s, x + Inches(0.1), y + Inches(0.31), Inches(2.75), Inches(0.36), d, size=8.6, color=GRAY, line_spacing=1.05)
    # 验收标准
    add_rect(s, Inches(6.75), Inches(4.15), Inches(6.03), Inches(2.55), AMBER_L, line="FDE68A",
             shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.06)
    add_text(s, Inches(6.95), Inches(4.25), Inches(5.7), Inches(0.35), "验收标准（可验证）", size=14, bold=True, color=AMBER)
    add_bullets(s, [
        "`/agent` 示例任务 → COMPLETED，7 个步骤（规划/调用/结果/最终）正常展示",
        "接口：任务/历史/详情/工具/SSE 全部可用；401 与越权访问被拒绝",
        "`mvn test` 35 个测试通过；`docker compose up -d --build` 后 4 容器健康",
        "华为云 ECS 公网访问 `/agent` 可完成任务；文档/录屏/PPT 提交齐全",
    ], Inches(6.9), Inches(4.68), Inches(5.75), Inches(1.95), size=11.3, space_after=4)
    add_notes(s, "需求重点不是页面数量，而是“自然语言 → 规划 → 工具 → 结果 → 步骤可追踪”的闭环；"
                 "同时要求无密钥也能稳定演示。")

    # ---------------- Slide 6 总体架构 ----------------
    s = new_slide(prs, 6, "总体架构：分层单体 + 可插拔 AI Agent 子系统", "保持既有业务不动，Agent 能力独立成层")
    add_bullets(s, [
        "接入层：Filter → 鉴权拦截（JWT+Redis）→ ApiResponseAdvice / 统一异常 → Controller × 12",
        "业务服务层：AgentService + 既有翻译/文档/对话/术语/质量/润色/认证/点数/会员/支付服务",
        "AI Agent 子系统（新增）：AgentOrchestrator · RuleBasedPlanner · DashscopeChatClient · AgentToolRegistry + 7 工具 · 任务/步骤记忆",
        "数据层：JPA 24 实体 / 25 张表 + 4 视图；新增 `agent_tasks`、`agent_steps`",
        "基础设施：MySQL 8 · Redis · S3 兼容对象存储（RustFS 容器 / MinIO SDK）· RocketMQ（可选）· OpenAI 兼容大模型端点（默认 DashScope）/ 阿里云 MT（可选）",
        "部署：多阶段 Dockerfile + Docker Compose（app + mysql + redis + minio/RustFS）→ 华为云 ECS（已实测 4 容器 healthy + 公网访问）",
    ], Inches(0.55), Inches(1.55), Inches(5.25), Inches(5.2), size=12.4, space_after=8)
    add_image_fit(s, os.path.join(DIAG, "architecture.png"), Inches(5.95), Inches(1.5), Inches(6.9), Inches(5.35))
    add_text(s, Inches(5.95), Inches(6.88), Inches(6.9), Inches(0.25),
             "总体架构（scripts/build_diagrams.py 生成）", size=9, color=GRAY, align=PP_ALIGN.CENTER)
    add_notes(s, "架构上保持单体分层，把 Agent 做成独立的可插拔子系统：Controller 薄、Service 复用、工具层封装外部能力，数据层新增两张表记录过程。")

    # ---------------- Slide 7 Agent 编排 ----------------
    s = new_slide(prs, 7, "核心技术 1：AI Agent 编排循环（规划 → 调用 → 观察 → 收敛）", "自研 function calling 循环 + 规则降级路径")
    add_bullets(s, [
        "循环：LLM 决策 tool_calls → 逐个执行工具 → 结果以 `role=tool` 回填 → 继续推理，最多 6 步",
        "记忆：同用户同 `sessionId` 最近 10 条完成任务注入上下文（500/800 字符截断）",
        "可追踪：`agent_tasks` 存汇总（模型/工具/Token/耗时/降级），`agent_steps` 存 PLAN/TOOL_CALL/TOOL_RESULT/FINAL/ERROR",
        "系统 Prompt 约束：事实性结果必须调用工具、不得编造、多步任务、最终中文总结",
        "接口：`POST /api/agent/tasks`、`GET /api/agent/tasks`、`GET /api/agent/tasks/{id}`、`GET /api/agent/tools`、`GET /api/agent/stream`（SSE）",
        "降级：无 Key/模型异常且无观察 → RuleBasedPlanner；已有观察 → 模板汇总；超最大步数 → FAILED",
    ], Inches(0.55), Inches(1.55), Inches(5.15), Inches(5.3), size=12.2, space_after=8)
    add_image_fit(s, os.path.join(DIAG, "agent-loop.png"), Inches(5.85), Inches(1.45), Inches(7.0), Inches(5.35))
    add_text(s, Inches(5.85), Inches(6.88), Inches(7.0), Inches(0.25),
             "Agent 编排循环与降级路径（assets/diagrams/agent-loop.png）", size=9, color=GRAY, align=PP_ALIGN.CENTER)
    add_notes(s, "这是本次改造最核心的部分。Agent 不是单轮问答：它拿到用户指令后，由大模型选择工具和参数，"
                 "工具执行结果以 role=tool 回填，模型继续推理，直到给出最终答复；每一步都落库并通过 SSE 或页面时间线展示。")

    # ---------------- Slide 8 工具协议 ----------------
    s = new_slide(prs, 8, "核心技术 2：工具协议与封装（Tool Registry）", "封装边界：业务能力 → 带 JSON Schema 的函数")
    add_bullets(s, [
        "协议 `AgentTool`：`name()` · `description()` · `inputSchema()`（JSON Schema）· `execute(AgentContext, Map) → Map`",
        "注册表 `AgentToolRegistry`：Spring 自动收集 `List<AgentTool>`，生成 OpenAI `tools` 定义；**新增工具只加 1 个类，0 控制器改动**",
        "服务端构造 `AgentContext`（userId/sessionId/taskId），不信任模型传入用户身份；术语/任务按用户隔离",
        "异常隔离：单工具异常或非法 JSON 参数 → `{\"error\": ...}` 作为观察回填模型继续；步骤表记录 FAILED 与耗时",
    ], Inches(0.55), Inches(1.55), Inches(12.2), Inches(1.75), size=12.4, space_after=5)
    tool_rows = [
        ["工具", "复用的平台服务", "输入要点", "兜底/说明"],
        ["translate_text", "TranslationService.translate", "sourceText, targetLanguage, engine?, useTerminology", "无 Key 用 MOCK；点数不足自动匿名重试"],
        ["detect_language", "TranslationService.detectLanguage", "text", "Qwen → 阿里云 → 规则 三级降级"],
        ["search_terminology", "TerminologyService.searchTerminologyEntries", "keyword, source/targetLanguage?, limit", "createdBy=当前用户，最多 50 条"],
        ["add_terminology", "TerminologyService.createTerminologyEntry", "sourceTerm, targetTerm, 语言对, category?", "createdBy=当前用户"],
        ["assess_quality", "QualityAssessmentService.assess", "sourceText, targetText, targetLanguage", "异常/无 Key 走本地启发式（degraded=true）"],
        ["polish_text", "PolishService.polish", "mtText, style?, 语言对?", "无 Key 返回原文并说明"],
        ["get_points", "PointsService.getBalance", "无", "当前用户点数余额"],
    ]
    add_table(s, tool_rows, Inches(0.55), Inches(3.45), Inches(12.23), col_widths=[1.7, 3.6, 3.6, 3.4],
              font_size=10, row_h=Inches(0.39), header_h=Inches(0.38), first_col_bold=False)
    add_notes(s, "工具层是封装的边界：业务能力被声明为有 Schema 的函数，大模型按协议调用；"
                 "编排器只关心状态机和持久化，不关心具体业务，因此新增工具几乎零改动。")

    # ---------------- Slide 9 LLM 客户端封装 ----------------
    s = new_slide(prs, 9, "LLM 接入：统一客户端 DashscopeChatClient", "OpenAI 兼容协议 · 零新增依赖 · 超时与异常统一")
    card(s, Inches(0.55), Inches(1.55), Inches(5.9), Inches(4.95), "设计要点（ADR-01）", [
        "复用现有 `DashscopeProperties`：base-url / api-key / temperature + 双模型路由：`DASHSCOPE_MODEL` 用于在线翻译等普通 LLM 能力（实测 `deepseek-v4.1-flash-1017`），`DASHSCOPE_AGENT_MODEL` 用于 Agent（实测 `deepseek-v4.1-flash-1214`，留空复用）；`DASHSCOPE_BASE_URL` 可切任意兼容端点",
        "请求：`messages`（system/user/assistant(tool_calls)/tool）+ `tools` + `tool_choice=auto`",
        "响应解析：`content`、`tool_calls[]{id,name,arguments}`、`usage`、`finish_reason`",
        "超时 `app.agent.timeout-seconds=60s`；4xx/5xx/超时统一包装 `AgentLlmException`（401 提示检查 Key）",
        "不触碰既有 4 处 LLM 调用（翻译/客服/润色/质量评估），保证回归安全；后续可平滑迁移 Spring AI ChatClient",
        "6 个客户端单测覆盖请求体/响应解析/配置判断",
    ], size=11.9)
    # 右侧伪代码卡片
    add_rect(s, Inches(6.65), Inches(1.55), Inches(6.13), Inches(4.95), "0F172A", line=None,
             shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.04)
    add_text(s, Inches(6.88), Inches(1.7), Inches(5.7), Inches(0.35), "请求与循环（示意）", size=13, bold=True, color="93C5FD")
    code = (
        "POST ${ai.dashscope.base-url}\n"
        "Authorization: Bearer ${DASHSCOPE_API_KEY}\n"
        "{\n"
        "  \"model\": \"${DASHSCOPE_AGENT_MODEL:-deepseek-v4.1-flash-1214}\",\n"
        "  \"messages\": [system, user, assistant(tool_calls), tool],\n"
        "  \"tools\": [\n"
        "    {\"type\":\"function\",\"function\":{\n"
        "       \"name\":\"translate_text\",\n"
        "       \"description\":\"将文本翻译为目标语言...\",\n"
        "       \"parameters\":{...JSON Schema...}}}\n"
        "  ],\n"
        "  \"tool_choice\": \"auto\", \"temperature\": 0.2\n"
        "}\n"
        "\n"
        "→ choices[0].message.content / tool_calls\n"
        "→ usage.prompt_tokens / completion_tokens\n"
        "→ 工具结果作为 role=tool 回填 → 下一轮推理"
    )
    add_text(s, Inches(6.88), Inches(2.18), Inches(5.72), Inches(4.1), code, size=10.2, color="E2E8F0",
             font="Consolas", line_spacing=1.2)
    add_notes(s, "封装上我们做了一个统一的 OpenAI 兼容客户端，既能对接通义千问 qwen3-max，也能通过环境变量切换其他兼容端点；"
                 "模型按用途分离：在线翻译等普通能力用 DASHSCOPE_MODEL（实测 deepseek-v4.1-flash-1017），Agent 用 DASHSCOPE_AGENT_MODEL（实测 deepseek-v4.1-flash-1214）；"
                 "所有异常统一成一种类型，编排器据此决定降级。")

    # ---------------- Slide 10 降级与可观测 ----------------
    s = new_slide(prs, 10, "降级策略与可观测性：真实大模型 + 无 Key 降级双路径", "两张表 + 时间线 + Actuator 指标")
    add_bullets(s, [
        "双路径均已实测：在线翻译等 `DASHSCOPE_MODEL=deepseek-v4.1-flash-1017`；Agent `DASHSCOPE_AGENT_MODEL=deepseek-v4.1-flash-1214`（`fallback=false`、7 步、自主规划 `translate_text→assess_quality`）；无 Key 规则降级",
        "在线翻译修复：`/translate`、`/translate/batch`（接真实批量接口）、`/document` 引擎下拉统一 `QWEN`/`ALIBABA_CLOUD`，字段 `translationEngine`；引擎失败不扣点（`usedPoints=0`），成功才扣点",
        "未配置 `DASHSCOPE_API_KEY` → 规则规划器（关键词意图；文本/目标语言抽取；`{{tool.field}}` 占位符）",
        "模型异常且尚无观察 → 规则降级；已有观察 → 模板汇总；循环超限 → 任务 FAILED + ERROR 步骤",
        "非法 JSON 参数 / 未知工具 / 工具异常 → 记录 FAILED 步骤并回填错误，模型可恢复",
        "Actuator 实测：`/actuator/health`=`{\"status\":\"UP\"}`；`/actuator/metrics`、`/actuator/prometheus` 均 200",
        "页面 `/agent`：答复卡片 + 步骤时间线（入出参折叠）+ 历史任务 + 工具清单；纯文本最终答复",
    ], Inches(0.55), Inches(1.55), Inches(5.65), Inches(5.25), size=11.4, space_after=6)
    # 右侧截图（真实大模型实测）
    add_image_fit(s, os.path.join(SHOT, "ui-agent-llm-result.png"), Inches(6.45), Inches(1.45), Inches(6.35), Inches(5.35))
    add_text(s, Inches(6.45), Inches(6.84), Inches(6.35), Inches(0.25),
             "实测截图：真实大模型 deepseek-v4.1-flash-1214（7 步、fallback=false）", size=9, color=GRAY, align=PP_ALIGN.CENTER)
    add_notes(s, "为保证课堂演示和离线环境稳定，Agent 内置规则降级路径；同时我们已用兼容端点实测真实大模型："
                 "模型自主规划 translate_text → assess_quality，7 步完成、fallback=false，页面无 JS 报错，Actuator 端点均 200。")

    # ---------------- Slide 11 数据模型与接口 ----------------
    s = new_slide(prs, 11, "数据模型与接口设计", "25 张基础表 + 4 视图；新增 agent_tasks / agent_steps")
    add_bullets(s, [
        "`agent_tasks`：id、session_id、user_id、title、prompt、status、plan_summary、final_answer、steps_count、used_tools、model、fallback、total_tokens、duration_ms、error_message、created_at、completed_at",
        "`agent_steps`：id、task_id(FK)、step_order、step_type、tool_name、tool_input、tool_output、content、status、duration_ms、created_at",
        "仓库：按用户分页 · 按 ID+用户归属校验 · 同用户同 session 历史窗口查询",
        "初始化脚本：`database/04_agent_tables.sql`；修复原 01/02 脚本 user_id 类型不一致，全新 MySQL 一键执行 01~04 通过",
        "统一响应 `{success,message,data,error}`；异常映射 400/401/402/409/413/500；`/api/agent/**` 自动鉴权",
    ], Inches(0.55), Inches(1.55), Inches(5.55), Inches(5.2), size=11.8, space_after=7)
    add_image_fit(s, os.path.join(DIAG, "agent-er.png"), Inches(6.25), Inches(1.45), Inches(6.55), Inches(5.3))
    add_text(s, Inches(6.25), Inches(6.84), Inches(6.55), Inches(0.25),
             "Agent 数据模型 ER 图（assets/diagrams/agent-er.png）", size=9, color=GRAY, align=PP_ALIGN.CENTER)
    add_notes(s, "数据模型与接口遵循现有工程约定：统一响应包装、统一异常、JWT 鉴权；"
                 "新增的两张表分别承载任务汇总和步骤轨迹，并用 sessionId + 历史窗口支持多轮记忆。")

    # ---------------- Slide 12 体系结构评估过程 ----------------
    s = new_slide(prs, 12, "体系结构分析与评估：场景法 + 轻量 ATAM", "按“输入—效用树—场景—分析—证据—改进”完整执行")
    # 左：5 步流程
    steps = [
        ("1 目标与输入", "需求/架构/源码/测试/PDF 选题"),
        ("2 质量属性效用树", "可用性·可修改性·安全·可测试·可部署·可观测·性能"),
        ("3 场景清单", "10 个高/中优先级场景（S1~S10）"),
        ("4 逐场景分析", "架构决策 × 敏感点/权衡点/风险/非风险"),
        ("5 证据与改进", "35 测试、真实 LLM 7 步、ECS 4 容器 healthy、接口/UI 冒烟、Actuator、SQL 验证；遗留项如实列出"),
    ]
    for i, (t, d) in enumerate(steps):
        y = Inches(1.55 + i * 0.98)
        add_rect(s, Inches(0.55), y, Inches(5.9), Inches(0.82), WHITE, line="DBEAFE",
                 shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.1)
        add_rect(s, Inches(0.55), y, Inches(0.16), Inches(0.82), BLUE, shape=MSO_SHAPE.RECTANGLE)
        add_text(s, Inches(0.82), y + Inches(0.07), Inches(5.5), Inches(0.3), t, size=13, bold=True, color=NAVY)
        add_text(s, Inches(0.82), y + Inches(0.41), Inches(5.5), Inches(0.32), d, size=10.5, color=GRAY)
    # 右：场景与结论
    add_rect(s, Inches(6.65), Inches(1.55), Inches(6.13), Inches(3.05), SKY, line="BFDBFE",
             shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.05)
    add_text(s, Inches(6.85), Inches(1.65), Inches(5.8), Inches(0.3), "高优先级评估场景（节选）", size=13.5, bold=True, color=NAVY)
    add_bullets(s, [
        "S1 可用性：无 Key → 规则降级完成任务，答复含译文+质量分 → **实测通过**",
        "S2 可靠性：LLM 异常/超时/超步数 → 降级或 FAILED → **单测覆盖**",
        "S3 安全：未登录 401；用户 B 读用户 A 任务 400 “任务不存在” → **实测通过**",
        "S4 可修改性：新增工具只增 1 个类、0 控制器改动 → **7 工具验证**",
        "S6 可部署性：ECS 上 `docker compose up -d --build` 4 容器 healthy、公网 `/agent` 实测 → **实测通过**",
        "S10 可测试性：35 个测试离线通过（8 类测试） → **实测通过**",
    ], Inches(6.82), Inches(2.02), Inches(5.85), Inches(2.48), size=10.4, space_after=3)
    add_rect(s, Inches(6.65), Inches(4.75), Inches(6.13), Inches(1.95), AMBER_L, line="FDE68A",
             shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.05)
    add_text(s, Inches(6.85), Inches(4.84), Inches(5.8), Inches(0.3), "评估结论与主要遗留风险", size=13.5, bold=True, color=AMBER)
    add_bullets(s, [
        "满足：本地与华为云 ECS 实测满足可用性/降级、可修改性、可测试性、可部署性、可观测性、演示级性能",
        "基本满足：安全（生产需收紧 CORS/Actuator/默认密钥）",
        "遗留待补：VMware 内复跑与终端截图；控制台 HW-01/02 截图；复杂文档格式与支付/短信端到端；并发压测",
    ], Inches(6.82), Inches(5.18), Inches(5.85), Inches(1.45), size=10.2, space_after=3)
    add_notes(s, "评估不是只写结论。我们按 ATAM 的输入—步骤—场景分析完整走了一遍；"
                 "每个场景都对应到具体架构决策和实际证据，Docker 构建、ECS 部署与真实大模型调用均已完成实测，尚未补齐的 VMware 与控制台截图如实列在遗留项。")

    # ---------------- Slide 13 权衡与风险 ----------------
    s = new_slide(prs, 13, "关键架构权衡与风险缓解（ADR 摘要）", "每个选择都有代价：明确记录权衡、风险与 Non-Goals")
    trade_rows = [
        ["权衡点", "选择", "收益", "代价 / 缓解"],
        ["LLM 客户端", "自研 DashscopeChatClient（WebClient+Jackson）", "零新依赖；协议可控；不动既有 4 处调用", "需维护协议解析；6 个单测覆盖；后续可迁 Spring AI"],
        ["可用性 vs 智能", "LLM 循环 + 规则降级双路径", "无 Key/断网可演示；可离线测试", "规则路径意图覆盖有限（如未覆盖 add_terminology）"],
        ["可观测 vs 成本", "步骤全量落库（2 张表）+ SSE", "过程可追踪、可回放、可审计", "截断 4000 字符 + maxSteps 6 + 历史窗口 10"],
        ["架构形态", "单体分层 + 可插拔 Agent 包（不拆微服务）", "交付快、事务/鉴权复用、演示稳定", "扩展性受限；边界清晰，保留未来拆分空间"],
        ["数据库演进", "SQL 脚本 01~04 + ddl-auto=update", "首次部署与实体自动补齐都可用", "生产建议 validate + Flyway/Liquibase"],
        ["监控与安全", "引入 Actuator/Prometheus；密钥全环境变量", "健康检查/指标；仓库无真实密钥", "Actuator/CORS 需网络层收敛；JWT 默认值需替换"],
    ]
    add_table(s, trade_rows, Inches(0.55), Inches(1.55), Inches(12.23), col_widths=[1.45, 3.0, 3.9, 4.2],
              font_size=9.8, row_h=Inches(0.63), header_h=Inches(0.4), first_col_bold=True)
    add_rect(s, Inches(0.55), Inches(6.08), Inches(12.23), Inches(0.76), RED_L, line="FECACA",
             shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.08)
    add_text(s, Inches(0.72), Inches(6.16), Inches(11.9), Inches(0.62),
             "风险缓解重点：R-01 已在华为云 ECS 实测（4 容器 healthy、公网 `/agent` 与文档翻译通过；`quay.io` 镜像兜底）· R-02 已用兼容端点实测 7 步 function calling · "
             "R-05 生产需收紧 CORS/Actuator/默认密钥 · R-07 SSE 任务重启丢失（演示可接受，后续可加恢复扫描）",
             size=10.6, color="7F1D1D", line_spacing=1.3)
    add_notes(s, "架构没有“全都要”。比如自研 LLM 客户端换来零新依赖与回归安全，代价是协议维护；"
                 "步骤落库带来可观测性，我们用截断与步数上限控制成本。")

    # ---------------- Slide 14 Docker ----------------
    s = new_slide(prs, 14, "Docker 容器化封装：一键启动全套依赖", "多阶段镜像 · 4 容器编排 · 健康检查 · 配置外置")
    add_bullets(s, [
        "多阶段 `Dockerfile`：`maven:3.9-eclipse-temurin-21` 构建 → `eclipse-temurin:21-jre` 运行；非 root `appuser`；`HEALTHCHECK → /actuator/health`；默认 `prod` profile",
        "`docker-compose.yml` 4 服务：`app` + `mysql:8.0` + `redis:7-alpine` + `rustfs/rustfs`（S3 兼容对象存储，替代已下架的 MinIO 官方镜像，应用仍走 MinIO SDK 无改动）；健康检查 + `depends_on: service_healthy`",
        "MySQL 首次启动只读挂载 `database/01~04*.sql` 自动建表初始化（不挂载真实数据 dump）；5 个数据卷持久化（含 `minio-data/minio-logs`）",
        "配置外置 `.env`：数据库密码 / 对象存储密钥 / JWT_SECRET / DASHSCOPE_API_KEY、BASE_URL、MODEL / 端口 / APP_BASE_URL / MAVEN_MIRROR_URL / JAVA_OPTS；`.dockerignore` 排除大文件",
        "**华为云 ECS 实测**：`docker compose build app` 约 407s 成功；4 容器全部 `healthy`；日志 `已创建 MinIO 桶: translation-dev`",
        "遗留：VMware 内复跑并补 DKR-01~06 终端截图；控制台 HW-01/02 截图由小组补充",
    ], Inches(0.55), Inches(1.55), Inches(5.55), Inches(5.3), size=11.2, space_after=7)
    add_image_fit(s, os.path.join(DIAG, "deployment.png"), Inches(6.2), Inches(1.5), Inches(6.6), Inches(5.25))
    add_text(s, Inches(6.2), Inches(6.84), Inches(6.6), Inches(0.25),
             "容器化与华为云部署拓扑（assets/diagrams/deployment.png）", size=9, color=GRAY, align=PP_ALIGN.CENTER)
    add_notes(s, "容器化做到一条命令起全套：数据库首次自动执行建表与初始化脚本，应用等三个依赖健康后再启动；"
                 "对象存储原计划用 MinIO，但官方镜像已下架，我们改用 S3 兼容的 RustFS，应用代码一行没改；镜像里不含任何密钥，全部通过 .env 注入。")

    # ---------------- Slide 15 华为云 ----------------
    s = new_slide(prs, 15, "华为云 ECS 部署：已实测上线（Docker Compose）", "实测：Huawei Cloud EulerOS 3.0 · 2 vCPU / 4 GiB · Docker 26.1.3 + Compose v2.27.0")
    flow = ["创建 ECS + EIP\n实测 EulerOS 3.0 / 2C4G", "安全组\n放行 22 / 7002（可选 9001）", "安装 Docker\n（华为云 docker-ce 源）",
            "上传代码/打包\n并配置 .env（600）", "compose up -d --build\n4 容器全部 healthy", "公网访问 /agent\n真实大模型 7 步 + Actuator"]
    for i, txt in enumerate(flow):
        x = Inches(0.55 + i * 2.06)
        add_rect(s, x, Inches(1.7), Inches(1.88), Inches(1.25), SKY if i % 2 == 0 else PURPLE_L,
                 line="BFDBFE" if i % 2 == 0 else "DDD6FE", shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.1)
        add_text(s, x + Inches(0.06), Inches(1.8), Inches(1.76), Inches(1.08), txt, size=9.8, bold=False,
                 color=NAVY if i % 2 == 0 else PURPLE, align=PP_ALIGN.CENTER, anchor=MSO_ANCHOR.MIDDLE, line_spacing=1.1)
        if i < len(flow) - 1:
            add_text(s, x + Inches(1.86), Inches(2.18), Inches(0.22), Inches(0.3), "›", size=18, bold=True, color=GRAY)
    card(s, Inches(0.55), Inches(3.25), Inches(4.1), Inches(3.35), "安全与运维", [
        "安全组最小暴露：22（限定 IP）、7002；9001 仅按需临时放行",
        "`.env` 权限 600；替换默认密码与 JWT_SECRET；密钥不进 Git",
        "Actuator 仅内网可见（Nginx/安全组）；生产建议 HTTPS 反代",
        "运维：`docker compose logs/ps/restart`、mysqldump 备份、数据卷备份",
        "演示结束及时释放 ECS/EIP，避免继续计费",
    ], size=10.8)
    card(s, Inches(4.85), Inches(3.25), Inches(4.0), Inches(3.35), "实测结果与避坑（2026-12-25）", [
        "4 容器 healthy：app / mysql / redis / minio(RustFS)",
        "`/actuator/health`=UP，metrics/prometheus 200",
        "公网 `/agent`：真实大模型 7 步、约 8s（`ui-agent-cloud.png`）",
        "文档翻译：上传→异步翻译（约4~5s）→下载中文译文 200",
        "避坑：`MAVEN_MIRROR_URL` 加速构建；RustFS 走 `quay.io` 拉取后 tag；HSS SSH 封禁用 VNC 解封",
    ], title_color=AMBER, fill=AMBER_L, border="FDE68A", size=10.2)
    card(s, Inches(9.05), Inches(3.25), Inches(3.73), Inches(3.35), "验证与截图清单", [
        "HW-01 ECS 实例详情（待小组补）",
        "HW-02 安全组入方向规则（待小组补）",
        "HW-03 Docker/Compose 版本（实测 26.1.3 / v2.27.0）",
        "HW-04 公网 /agent 实测：`ui-agent-cloud.png` ✓",
        "HW-05（可选）SWR 镜像列表（待补）",
        "详见 07 文档 6.1 实测记录",
    ], title_color=GREEN, fill=GREEN_L, border="A7F3D0", size=10.3)
    add_notes(s, "云端我们选择了作业推荐且成本可控的华为云 ECS 方案，把镜像、编排和配置原样搬到云上；"
                 "我们在 ECS 上完成了真实构建部署：4 容器 healthy，公网访问真实大模型 7 步并截图，文档翻译上传→翻译→下载端到端通过；"
                 "只有控制台实例/安全组页面截图由小组补拍。")

    # ---------------- Slide 16 测试与验证 ----------------
    s = new_slide(prs, 16, "测试与验证证据", "自动化测试 + 本地/云端端到端实测，如实标注遗留项")
    kpis = [
        ("35", "单元测试通过\n（8 个测试类）", BLUE, SKY),
        ("32", "新增 Agent 测试\n（6/8/3/7/8）", PURPLE, PURPLE_L),
        ("263", "主源码文件编译通过\n（JDK 17 覆盖验证）", BLUE, SKY),
        ("25 + 4", "基础表 + 视图\nMySQL 8 初始化通过", GREEN, GREEN_L),
        ("4/4", "ECS 容器 healthy\n真实 LLM 7 步 / 文档翻译", AMBER, AMBER_L),
    ]
    for i, (num, label, c, f) in enumerate(kpis):
        kpi_card(s, Inches(0.55 + i * 2.48), Inches(1.55), Inches(2.33), Inches(1.25), num, label, color=c, fill=f)
    add_bullets(s, [
        "**单元测试**：`mvn -B -Djava.version=17 test` → `Tests run: 35, Failures: 0, Errors: 0`；`DashscopeChatClientTest(6)`、`RuleBasedPlannerTest(8)`、`AgentToolRegistryTest(3)`、`AgentOrchestratorTest(7)`、`AgentServiceImplTest(8)` + 既有 3 个文档翻译器测试",
        "**本地接口/页面冒烟**：无 Key 5 类意图 COMPLETED；未登录 401、越权 400；SSE 7 条事件；Playwright `/agent` 无 JS 报错（`ui-agent-result.png` 等）",
        "**真实大模型（双模型）**：在线翻译等 `DASHSCOPE_MODEL=deepseek-v4.1-flash-1017`（`/translate` 实测真实译文）；Agent `DASHSCOPE_AGENT_MODEL=deepseek-v4.1-flash-1214`（`fallback=false`，翻译+评估 7 步 ≈8~10s；点数查询 4 步；语言检测 `fr`；术语新增/检索；翻译+润色 7 步；`ui-agent-llm-result.png`）",
        "**全站前端巡检（2026-12-25）**：Apple 浅/深主题；修复 `document`/`moments`/`history`/`batch`/首页 Toast 误判、`/translate` 重复 id、全局表单处理器与移动端 12px 溢出、未登录 401；`/history` 真实历史；个人资料/统计/设置/术语库（编辑 + CSV/JSON 导入导出）接入真实接口；新增帮助/关于/API 文档等 6 页，全站主路由无 500/404/JS 报错",
        "**华为云 ECS 实测**：`docker compose build app` 成功、4 容器 healthy、Actuator UP/metrics/prometheus 200；公网 `/agent` 真实大模型 7 步（`ui-agent-cloud.png`）；TXT 文档上传→翻译→下载 200（RustFS 读写正常）",
        "**配置与运行**：`docker compose config --services` → `minio mysql redis app`；prod profile 本地运行无 SQL 调试日志",
        "**遗留项（如实列出）**：VMware 内复跑与终端截图；控制台 HW-01/02/05 截图；复杂文档格式与支付/短信端到端；并发压测",
    ], Inches(0.55), Inches(3.0), Inches(12.23), Inches(3.6), size=10.7, space_after=4)
    add_notes(s, "32 个新增 Agent 单测不依赖网络和数据库，覆盖 LLM 循环、降级、最大步数、非法参数与越权；"
                 "本地与华为云 ECS 都完成了真实大模型和文档翻译的端到端实测；还差的是 VMware 复跑、控制台截图和录屏，文档中如实列出。")

    # ---------------- Slide 17 演示与备用 ----------------
    s = new_slide(prs, 17, "现场演示流程与备用方案", "同一页面自动适配：有 Key 走 LLM function calling，无 Key 走规则降级")
    card(s, Inches(0.55), Inches(1.55), Inches(5.95), Inches(2.45), "现场演示（约 2 分钟）", [
        "打开 `http://<主机>:7002/agent`（提前登录）",
        "点击快捷示例“翻译 + 质量评估” → 展示最终答复与 7 步时间线",
        "展开 TOOL_CALL / TOOL_RESULT 的入出参 JSON",
        "有 Key：指出“模型决策：调用工具 [...]”；无 Key：指出“规则降级”徽标",
        "展示历史任务回放 + `curl /actuator/health` 返回 UP",
    ], size=11.2)
    card(s, Inches(0.55), Inches(4.2), Inches(5.95), Inches(2.45), "备用方案（断网/无 Key/环境异常）", [
        "无 Key / DashScope 不可达：直接用规则降级路径演示，功能闭环完整",
        "Docker/依赖未就绪：使用已打包 jar 本地运行，或播放 15 分钟录屏",
        "MySQL/Redis 启动失败：播放录屏 + 展示已保存截图（ui-agent-result.png 等）",
        "云端不可用：展示公网实测截图 `ui-agent-cloud.png` 与 07 文档 6.1 实测输出（控制台截图待补）",
    ], title_color=AMBER, fill=AMBER_L, border="FDE68A", size=11.2)
    add_image_fit(s, os.path.join(SHOT, "ui-agent-detect.png"), Inches(6.75), Inches(1.55), Inches(6.05), Inches(4.75))
    add_text(s, Inches(6.75), Inches(6.36), Inches(6.05), Inches(0.3),
             "实测截图：语言检测任务（真实大模型 detect_language · 4 步）", size=9, color=GRAY, align=PP_ALIGN.CENTER)
    add_notes(s, "如果现场网络或 Key 有问题，系统会自动走规则降级，演示流程不中断；"
                 "我们也提前录了 15 分钟完整操作视频和截图作为备份。")

    # ---------------- Slide 18 总结 ----------------
    s = new_slide(prs, 18, "总结与展望", "致谢 + Q&A")
    card(s, Inches(0.55), Inches(1.55), Inches(6.05), Inches(4.65), "完成情况与收获", [
        "AI Agent 子系统：编排循环 + 7 工具 + 令牌/步骤记忆 + 规则降级 + 异常隔离",
        "LLM 封装：统一 OpenAI 兼容客户端，超时/异常规范，6 个单测",
        "可观测与部署：agent_tasks/agent_steps、Actuator/Prometheus、多阶段 Docker + Compose、华为云 ECS 实测上线",
        "证据化交付：35 个测试通过、MySQL 01~04 验证、真实 LLM 7 步（本地+云端）、ECS 文档翻译端到端、10 份文档 + Word/PPTX",
        "收获：理解 Agent 循环/工具协议/Prompt 与上下文工程；掌握场景法/轻量 ATAM 的权衡与证据化评估",
    ], size=11.7)
    card(s, Inches(6.8), Inches(1.55), Inches(5.98), Inches(2.35), "后续工作", [
        "补齐 VMware 复跑、控制台 HW-01/02 截图与小组信息；录制 15 分钟演示视频",
        "生产加固：CORS 白名单、Actuator 内网化、强制 JWT_SECRET、ddl-auto=validate + 迁移工具",
        "测试增强：Testcontainers 集成测试、Playwright E2E、并发压测与限流；复杂文档格式验证",
        "可平滑迁移 Spring AI 1.0 GA ChatClient；扩展更多工具与多 Agent 协作（评估后）",
    ], title_color=PURPLE, fill=PURPLE_L, border="DDD6FE", size=11.1)
    add_text(s, Inches(6.8), Inches(4.25), Inches(5.98), Inches(0.9), "谢谢！欢迎老师与同学提问", size=28, bold=True, color=NAVY, align=PP_ALIGN.CENTER)
    add_text(s, Inches(6.8), Inches(5.2), Inches(5.98), Inches(0.95),
             "项目仓库：github.com/LongLongMorty/translation-ai-agent\n交付物：deliverables/（01~10 文档 · Word · PPTX · 图表 · 截图）",
             size=10.5, color=GRAY, align=PP_ALIGN.CENTER, line_spacing=1.35)
    add_notes(s, "总结一下，我们交付了一个可运行、可降级、可部署的翻译 Agent 系统，也通过评估识别了真实的风险和演进方向。"
                 "我们的汇报到这里，谢谢大家，欢迎提问。")

    os.makedirs(DELIV, exist_ok=True)
    prs.save(OUT_PPTX)
    print("generated:", OUT_PPTX, "slides=", len(prs.slides), "size=%.1fKB" % (os.path.getsize(OUT_PPTX) / 1024.0))


if __name__ == "__main__":
    build()
