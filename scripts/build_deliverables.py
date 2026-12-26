# -*- coding: utf-8 -*-
"""将 deliverables/*.md 转换为排版后的 Word（.docx）文档。

依赖：python-docx、Pillow
支持：标题、段落、粗体、行内代码、链接（显示文本）、表格、代码块（含 mermaid）、引用块、
      列表（含任务复选框）、图片（自动缩放并加图注）。
"""
import os
import re
import sys

from docx import Document
from docx.enum.table import WD_TABLE_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Inches, Pt, RGBColor
from PIL import Image

BASE_DIR = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DELIV_DIR = os.path.join(BASE_DIR, "deliverables")

DOCS = [
    "01-需求文档.md",
    "02-设计文档-架构设计.md",
    "03-设计文档-功能设计.md",
    "04-软件体系结构分析与评估.md",
    "05-源码结构文档.md",
    "06-Docker部署文档.md",
    "07-华为云部署文档.md",
]

CN_FONT = "微软雅黑"
MONO_FONT = "Consolas"
BLUE = "1E3A8A"
BLUE2 = "2563EB"
GRAY = "64748B"
TOKEN_RE = re.compile(r"(\*\*.+?\*\*|`[^`]+`|!\[[^\]]*\]\([^)]+\)|\[[^\]]+\]\([^)]+\))")


# ---------------- 基础工具 ----------------

def set_rfonts(rpr, name):
    rfonts = rpr.find(qn("w:rFonts"))
    if rfonts is None:
        rfonts = OxmlElement("w:rFonts")
        rpr.append(rfonts)
    rfonts.set(qn("w:ascii"), name)
    rfonts.set(qn("w:hAnsi"), name)
    rfonts.set(qn("w:eastAsia"), name)


def set_run(run, font=CN_FONT, size=None, bold=None, color=None, italic=None):
    run.font.name = font
    rpr = run._element.get_or_add_rPr()
    set_rfonts(rpr, font)
    if size is not None:
        run.font.size = Pt(size)
    if bold is not None:
        run.bold = bold
    if italic is not None:
        run.italic = italic
    if color is not None:
        run.font.color.rgb = RGBColor.from_string(color)


def shade(element_pr, fill):
    shd = OxmlElement("w:shd")
    shd.set(qn("w:val"), "clear")
    shd.set(qn("w:color"), "auto")
    shd.set(qn("w:fill"), fill)
    element_pr.append(shd)


def setup_styles(doc):
    for style_name, size, color, before, after in [
        ("Normal", 10.5, "0F172A", 0, 4),
        ("Heading 1", 19, BLUE, 14, 8),
        ("Heading 2", 14.5, BLUE, 12, 6),
        ("Heading 3", 12.5, BLUE2, 9, 4),
        ("Heading 4", 11, BLUE2, 6, 3),
    ]:
        try:
            st = doc.styles[style_name]
        except KeyError:
            continue
        st.font.name = CN_FONT
        set_rfonts(st.element.get_or_add_rPr(), CN_FONT)
        st.font.size = Pt(size)
        st.font.color.rgb = RGBColor.from_string(color)
        st.paragraph_format.space_before = Pt(before)
        st.paragraph_format.space_after = Pt(after)
        st.paragraph_format.line_spacing = 1.2
    normal = doc.styles["Normal"]
    normal.paragraph_format.line_spacing = 1.25
    normal.paragraph_format.space_after = Pt(4)
    # 页边距
    for sec in doc.sections:
        sec.top_margin = Inches(0.85)
        sec.bottom_margin = Inches(0.85)
        sec.left_margin = Inches(0.9)
        sec.right_margin = Inches(0.9)


def add_footer(doc):
    sec = doc.sections[0]
    p = sec.footer.paragraphs[0]
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    r = p.add_run("软件体系结构小组大作业 · 智能翻译助手（translation-ai-agent） · 第 ")
    set_run(r, CN_FONT, 8.5, color=GRAY)
    page_run = p.add_run()
    set_run(page_run, CN_FONT, 8.5, color=GRAY)
    f1 = OxmlElement("w:fldChar"); f1.set(qn("w:fldCharType"), "begin")
    it = OxmlElement("w:instrText"); it.set(qn("xml:space"), "preserve"); it.text = " PAGE "
    f2 = OxmlElement("w:fldChar"); f2.set(qn("w:fldCharType"), "end")
    page_run._r.append(f1); page_run._r.append(it); page_run._r.append(f2)
    r2 = p.add_run(" 页")
    set_run(r2, CN_FONT, 8.5, color=GRAY)


# ---------------- 行内格式 ----------------

def add_inline(paragraph, text, size=None, bold=None, color=None, italic=None):
    text = text.replace("<br>", " ")
    for part in TOKEN_RE.split(text):
        if not part:
            continue
        if part.startswith("**") and part.endswith("**") and len(part) > 4:
            run = paragraph.add_run(part[2:-2])
            set_run(run, CN_FONT, size, True if bold is None else bold, color, italic)
        elif part.startswith("`") and part.endswith("`") and len(part) > 2:
            run = paragraph.add_run(part[1:-1])
            set_run(run, MONO_FONT, (size or 10) - 1, bold, "B91C1C", italic)
        elif part.startswith("[") and "](" in part:
            m = re.match(r"\[([^\]]+)\]\(([^)]+)\)", part)
            run = paragraph.add_run(m.group(1) if m else part)
            set_run(run, CN_FONT, size, bold, color, italic)
        elif part.startswith("![") and "](" in part:
            m = re.match(r"!\[([^\]]*)\]\(([^)]+)\)", part)
            run = paragraph.add_run(m.group(1) if m else "")
            set_run(run, CN_FONT, size, bold, color, italic)
        else:
            run = paragraph.add_run(part)
            set_run(run, CN_FONT, size, bold, color, italic)


# ---------------- 块级元素 ----------------

def add_heading(doc, level, text):
    lvl = min(max(level, 1), 4)
    p = doc.add_heading("", level=lvl)
    sizes = {1: 19, 2: 14.5, 3: 12.5, 4: 11}
    colors = {1: BLUE, 2: BLUE, 3: BLUE2, 4: BLUE2}
    add_inline(p, text, size=sizes[lvl], bold=True, color=colors[lvl])
    return p


def add_code_block(doc, lines):
    p = doc.add_paragraph()
    pf = p.paragraph_format
    pf.left_indent = Inches(0.12)
    pf.space_before = Pt(2)
    pf.space_after = Pt(5)
    pf.line_spacing = 1.05
    shade(p._p.get_or_add_pPr(), "F1F5F9")
    # 左边框
    pPr = p._p.get_or_add_pPr()
    borders = OxmlElement("w:pBdr")
    left = OxmlElement("w:left")
    left.set(qn("w:val"), "single"); left.set(qn("w:sz"), "12"); left.set(qn("w:space"), "6"); left.set(qn("w:color"), "93C5FD")
    borders.append(left)
    pPr.append(borders)
    for idx, ln in enumerate(lines):
        run = p.add_run(ln if ln else " ")
        set_run(run, MONO_FONT, 8.5, color="0F172A")
        if idx < len(lines) - 1:
            run.add_break()


def split_row(line):
    s = line.strip()
    if s.startswith("|"):
        s = s[1:]
    if s.endswith("|"):
        s = s[:-1]
    return [c.strip() for c in s.split("|")]


def write_cell(cell, text, size=8.8, bold=False, color="0F172A"):
    p = cell.paragraphs[0]
    p.paragraph_format.space_before = Pt(0)
    p.paragraph_format.space_after = Pt(0)
    p.paragraph_format.line_spacing = 1.12
    add_inline(p, text, size=size, bold=bold if bold else None, color=color)


def add_table(doc, header, rows):
    ncols = len(header)
    table = doc.add_table(rows=1 + len(rows), cols=ncols)
    table.style = "Table Grid"
    table.alignment = WD_TABLE_ALIGNMENT.CENTER
    table.autofit = True
    # 表头
    for c, txt in enumerate(header):
        cell = table.rows[0].cells[c]
        write_cell(cell, txt, size=8.8, bold=True, color=BLUE)
        shade(cell._tc.get_or_add_tcPr(), "DBEAFE")
        # 表头跨页重复
        trPr = table.rows[0]._tr.get_or_add_trPr()
        th = OxmlElement("w:tblHeader"); th.set(qn("w:val"), "true"); trPr.append(th)
    for r_idx, row in enumerate(rows):
        for c in range(ncols):
            txt = row[c] if c < len(row) else ""
            write_cell(table.rows[r_idx + 1].cells[c], txt, size=8.6)
            if r_idx % 2 == 1:
                shade(table.rows[r_idx + 1].cells[c]._tc.get_or_add_tcPr(), "F8FAFC")
    # 表格后空段
    sp = doc.add_paragraph()
    sp.paragraph_format.space_after = Pt(2)
    sp.paragraph_format.line_spacing = 1.0


def add_image(doc, alt, rel_path):
    width_limit = None
    if "|w=" in rel_path:
        rel_path, w = rel_path.rsplit("|w=", 1)
        try:
            width_limit = float(w)
        except ValueError:
            width_limit = None
    path = os.path.normpath(os.path.join(DELIV_DIR, rel_path))
    if not os.path.exists(path):
        p = doc.add_paragraph()
        add_inline(p, "【图片缺失：%s】" % rel_path, size=9, color="B91C1C")
        return
    try:
        with Image.open(path) as im:
            w, h = im.size
    except Exception:
        w, h = 16, 9
    max_w, max_h = 6.5, 7.4
    if width_limit:
        max_w = min(max_w, width_limit)
    width_in = min(max_w, max_h * w / float(h))
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    p.paragraph_format.space_before = Pt(4)
    p.paragraph_format.space_after = Pt(2)
    p.add_run().add_picture(path, width=Inches(width_in))
    if alt:
        cap = doc.add_paragraph()
        cap.alignment = WD_ALIGN_PARAGRAPH.CENTER
        cap.paragraph_format.space_after = Pt(6)
        add_inline(cap, "图/截图：" + alt, size=8.5, color=GRAY)


def add_list_item(doc, prefix, text, level):
    p = doc.add_paragraph()
    pf = p.paragraph_format
    pf.left_indent = Inches(0.22 + 0.24 * level)
    pf.first_line_indent = Inches(-0.2)
    pf.space_after = Pt(2)
    pf.line_spacing = 1.22
    r = p.add_run(prefix)
    set_run(r, CN_FONT, 10.3, color=BLUE2 if prefix == "• " else "0F172A")
    add_inline(p, text, size=10.3)


def add_quote(doc, text):
    p = doc.add_paragraph()
    pf = p.paragraph_format
    pf.left_indent = Inches(0.25)
    pf.space_after = Pt(3)
    pf.line_spacing = 1.2
    r = p.add_run("▎ ")
    set_run(r, CN_FONT, 9.8, bold=True, color="3B82F6")
    add_inline(p, text, size=9.6, color="475569")


def smart_join(parts):
    out = ""
    for part in parts:
        part = part.strip()
        if not part:
            continue
        if not out:
            out = part
        elif re.search(r"[A-Za-z0-9`)]$", out) and re.match(r"^[A-Za-z0-9`(]", part):
            out += " " + part
        else:
            out += part
    return out


BLOCK_START_RE = re.compile(r"^(#{1,4}\s|```|\||>\s?|\s*[-*]\s|\s*\d+\.\s|!\[)")


def convert_md(md_path, docx_path):
    with open(md_path, "r", encoding="utf-8") as f:
        content = f.read()
    lines = content.splitlines()
    doc = Document()
    setup_styles(doc)
    add_footer(doc)
    doc.core_properties.title = os.path.splitext(os.path.basename(md_path))[0]
    doc.core_properties.author = "智能翻译助手课程小组"
    doc.core_properties.subject = "软件体系结构小组大作业"

    i = 0
    n = len(lines)
    img_count = 0
    table_count = 0
    while i < n:
        line = lines[i]
        s = line.strip()

        if not s:
            i += 1
            continue

        # 水平线
        if re.match(r"^-{3,}$", s) or re.match(r"^\*{3,}$", s):
            i += 1
            continue

        # 标题
        m = re.match(r"^(#{1,4})\s+(.*)$", s)
        if m and not s.startswith("```"):
            add_heading(doc, len(m.group(1)), m.group(2).strip())
            i += 1
            continue

        # 代码块
        if s.startswith("```"):
            lang = s[3:].strip().lower()
            i += 1
            buf = []
            while i < n and not lines[i].strip().startswith("```"):
                buf.append(lines[i].rstrip())
                i += 1
            if i < n:
                i += 1
            if lang == "mermaid":
                cap = doc.add_paragraph()
                cap.paragraph_format.space_after = Pt(1)
                add_inline(cap, "（Mermaid 图源，渲染后的图片见文内嵌入图）", size=8.5, color=GRAY)
            add_code_block(doc, buf)
            continue

        # 图片
        m = re.match(r"^!\[(.*?)\]\((.+?)\)\s*$", s)
        if m:
            add_image(doc, m.group(1).strip(), m.group(2).strip())
            img_count += 1
            i += 1
            continue

        # 表格
        if s.startswith("|") and i + 1 < n and re.match(r"^\s*\|[\s:\-|]+\|\s*$", lines[i + 1]):
            header = split_row(lines[i])
            i += 2
            rows = []
            while i < n and lines[i].strip().startswith("|"):
                rows.append(split_row(lines[i]))
                i += 1
            add_table(doc, header, rows)
            table_count += 1
            continue

        # 引用块
        if s.startswith(">"):
            qtext = s[1:].strip()
            if qtext:
                add_quote(doc, qtext)
            i += 1
            continue

        # 任务复选框列表
        m = re.match(r"^(\s*)[-*]\s+\[([ xX])\]\s+(.*)$", line)
        if m:
            checked = m.group(2).strip().lower() == "x"
            level = len(m.group(1)) // 2
            add_list_item(doc, "☑ " if checked else "☐ ", m.group(3), level)
            i += 1
            continue

        # 无序列表
        m = re.match(r"^(\s*)[-*]\s+(.*)$", line)
        if m:
            level = len(m.group(1)) // 2
            add_list_item(doc, "• ", m.group(2), level)
            i += 1
            continue

        # 有序列表
        m = re.match(r"^(\s*)(\d+)\.\s+(.*)$", line)
        if m:
            level = len(m.group(1)) // 2
            add_list_item(doc, "%s. " % m.group(2), m.group(3), level)
            i += 1
            continue

        # 普通段落：合并连续非块起始行
        parts = [line.strip()]
        i += 1
        while i < n:
            nxt = lines[i]
            if not nxt.strip() or BLOCK_START_RE.match(nxt):
                break
            parts.append(nxt.strip())
            i += 1
        p = doc.add_paragraph()
        p.paragraph_format.space_after = Pt(4)
        p.paragraph_format.line_spacing = 1.25
        add_inline(p, smart_join(parts), size=10.3)

    doc.save(docx_path)
    # 统计
    d2 = Document(docx_path)
    total_chars = sum(len(p.text) for p in d2.paragraphs)
    return len(d2.paragraphs), len(d2.tables), len(d2.inline_shapes), total_chars


def main():
    if not os.path.isdir(DELIV_DIR):
        print("deliverables directory not found:", DELIV_DIR)
        sys.exit(1)
    for name in DOCS:
        md = os.path.join(DELIV_DIR, name)
        if not os.path.exists(md):
            print("skip missing:", name)
            continue
        out = os.path.join(DELIV_DIR, os.path.splitext(name)[0] + ".docx")
        paras, tables, images, chars = convert_md(md, out)
        print("generated: %s | paras=%d tables=%d images=%d chars=%d size=%.1fKB" % (
            os.path.basename(out), paras, tables, images, chars, os.path.getsize(out) / 1024.0))


if __name__ == "__main__":
    main()
