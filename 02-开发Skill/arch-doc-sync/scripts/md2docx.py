#!/usr/bin/env python3
"""md2docx — 把架构设计说明书（Markdown）转成 DOCX，用于核对页数与自动排版。

为什么需要它：任务书要求说明书 40–70 页，而"字符数 ÷ 每页字数"的估算不可靠
（实测比真实排版少 3 页）。这个脚本用 python-docx 按固定排版参数（A4 / 正文 10.5pt /
1.2 倍行距）生成 DOCX，再由 LibreOffice 导出 PDF 数页 —— 参数写死，结果可复现。

用法：
    python md2docx.py <input.md> [正文字号=10.5] [行距=1.2]

覆盖的语法：标题、段落、列表、管道表格、围栏代码块、引用块、front-matter、图片（![alt](相对路径)）。
行内 **粗体** / `代码` / [链接](url) 会被压平（Word 里保持可读即可，不做精确还原）。

依赖：python-docx（`pip install python-docx`）。
"""
import os
import re
import sys

from docx import Document
from docx.enum.table import WD_TABLE_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Cm, Pt, RGBColor

BODY_FONT_CN = "宋体"
BODY_FONT_EN = "Times New Roman"
CODE_FONT = "Consolas"
BODY_PT = float(sys.argv[2]) if len(sys.argv) > 2 else 10.5
LINE = float(sys.argv[3]) if len(sys.argv) > 3 else 1.2
TABLE_PT = BODY_PT - 1.5


def set_run_font(run, size=None, bold=None, mono=False):
    run.font.name = CODE_FONT if mono else BODY_FONT_EN
    run._element.rPr.rFonts.set(qn("w:eastAsia"), CODE_FONT if mono else BODY_FONT_CN)
    if size:
        run.font.size = Pt(size)
    if bold is not None:
        run.bold = bold


INLINE = re.compile(r"(\*\*.+?\*\*|`[^`]+`|\[[^\]]+\]\([^)]+\))")


def add_inline(paragraph, text, size, bold_all=False, mono_all=False):
    for part in INLINE.split(text):
        if not part:
            continue
        bold, mono, chunk = bold_all, mono_all, part
        if part.startswith("**") and part.endswith("**") and len(part) > 4:
            bold, chunk = True, part[2:-2]
        elif part.startswith("`") and part.endswith("`") and len(part) > 2:
            mono, chunk = True, part[1:-1]
        else:
            m = re.fullmatch(r"\[([^\]]+)\]\(([^)]+)\)", part)
            if m:
                chunk = m.group(1)
        run = paragraph.add_run(chunk)
        set_run_font(run, size=size, bold=bold, mono=mono)


def shade(obj, hexcolor):
    el = obj._tc if hasattr(obj, "_tc") else obj._p.get_or_add_pPr()
    shd = OxmlElement("w:shd")
    shd.set(qn("w:val"), "clear")
    shd.set(qn("w:color"), "auto")
    shd.set(qn("w:fill"), hexcolor)
    el.append(shd)


def body_par(doc, text, size=None, indent=0.0, space_after=2):
    p = doc.add_paragraph()
    pf = p.paragraph_format
    pf.line_spacing = LINE
    pf.space_after = Pt(space_after)
    pf.space_before = Pt(0)
    if indent:
        pf.left_indent = Cm(indent)
    add_inline(p, text, size or BODY_PT)
    return p


def code_block(doc, lines):
    for line in lines:
        p = doc.add_paragraph()
        pf = p.paragraph_format
        pf.line_spacing = 1.0
        pf.space_after = Pt(0)
        pf.space_before = Pt(0)
        pf.left_indent = Cm(0.3)
        shade(p, "F4F5F7")
        set_run_font(p.add_run(line if line.strip() else " "),
                     size=max(BODY_PT - 2.0, 7.5), mono=True)


def quote(doc, text):
    p = doc.add_paragraph()
    pf = p.paragraph_format
    pf.line_spacing = LINE
    pf.left_indent = Cm(0.5)
    pf.space_after = Pt(2)
    add_inline(p, text, BODY_PT - 0.5)
    for run in p.runs:
        run.font.color.rgb = RGBColor(0x44, 0x44, 0x44)


def split_row(line):
    return [c.strip().replace("\\|", "|") for c in line.strip().strip("|").split("|")]


def add_table(doc, rows):
    header, body = rows[0], rows[1:]
    cols = max(len(r) for r in rows)
    table = doc.add_table(rows=1, cols=cols)
    table.style = "Table Grid"
    table.alignment = WD_TABLE_ALIGNMENT.CENTER
    table.autofit = True
    for i in range(cols):
        cell = table.rows[0].cells[i]
        cell.text = ""
        p = cell.paragraphs[0]
        p.paragraph_format.space_after = Pt(0)
        p.paragraph_format.line_spacing = 1.0
        add_inline(p, header[i] if i < len(header) else "", TABLE_PT, bold_all=True)
        shade(cell, "E8EEF5")
    for r in body:
        cells = table.add_row().cells
        for i in range(cols):
            cells[i].text = ""
            p = cells[i].paragraphs[0]
            p.paragraph_format.space_after = Pt(0)
            p.paragraph_format.line_spacing = 1.0
            add_inline(p, r[i] if i < len(r) else "", TABLE_PT)
    doc.add_paragraph().paragraph_format.space_after = Pt(2)



def add_image(doc, base_dir, rel):
    """插入居中图片；限制宽高，避免长图溢出页面。图片缺失时退化成文字，不中断排版。"""
    path = os.path.normpath(os.path.join(base_dir, rel))
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    p.paragraph_format.space_before = Pt(4)
    p.paragraph_format.space_after = Pt(6)
    if not os.path.exists(path):
        add_inline(p, f"[图片缺失: {rel}]", BODY_PT - 1)
        return
    width, height = Cm(15.5), None
    try:
        from PIL import Image
        w, h = Image.open(path).size
        max_w, max_h = Cm(15.5), Cm(21.0)
        scale = min(max_w / w, max_h / h)
        width = int(w * scale)
    except Exception:
        pass
    p.add_run().add_picture(path, width=width)


def main(src, dst):
    text = open(src, encoding="utf-8").read().replace("\r\n", "\n")
    # Word 不接受控制字符，先清掉（\b、\v 这类会直接破坏 XML）
    text = re.sub(r"[\x00-\x08\x0b\x0c\x0e-\x1f]", "", text).replace("\t", "    ")
    raw = text.split("\n")

    doc = Document()
    sec = doc.sections[0]
    sec.page_width, sec.page_height = Cm(21.0), Cm(29.7)
    sec.top_margin = sec.bottom_margin = Cm(2.2)
    sec.left_margin = sec.right_margin = Cm(2.0)

    style = doc.styles["Normal"]
    style.font.name = BODY_FONT_EN
    style.font.size = Pt(BODY_PT)
    style.element.rPr.rFonts.set(qn("w:eastAsia"), BODY_FONT_CN)

    n = len(raw)
    i = 0
    if raw and raw[0].strip() == "---":
        i = 1
        fm = []
        while i < n and raw[i].strip() != "---":
            fm.append(raw[i])
            i += 1
        i += 1
        for line in fm:
            if ":" in line:
                k, v = line.split(":", 1)
                p = doc.add_paragraph()
                p.paragraph_format.line_spacing = 1.0
                p.paragraph_format.space_after = Pt(1)
                add_inline(p, f"{k.strip()}：{v.strip()}", BODY_PT - 1.0)

    while i < n:
        line = raw[i]
        s = line.strip()
        if not s:
            i += 1
            continue
        if re.fullmatch(r"-{3,}|\*{3,}|_{3,}", s):
            i += 1
            continue
        if s.startswith("```"):
            i += 1
            block = []
            while i < n and not raw[i].strip().startswith("```"):
                block.append(raw[i].rstrip())
                i += 1
            i += 1
            code_block(doc, block)
            continue
        if s.startswith("|") and s.endswith("|"):
            rows = []
            while i < n and raw[i].strip().startswith("|"):
                cur = raw[i].strip()
                if not re.fullmatch(r"\|[\s:\-|]+\|", cur):
                    rows.append(split_row(cur))
                i += 1
            if rows:
                add_table(doc, rows)
            continue
        mi = re.match(r"^!\[([^\]]*)\]\(([^)]+)\)$", s)
        if mi:
            add_image(doc, os.path.dirname(os.path.abspath(src)), mi.group(2))
            i += 1
            continue
        m = re.match(r"^(#{1,6})\s+(.*)$", s)
        if m:
            level, text_h = len(m.group(1)), m.group(2)
            if level == 1:
                p = doc.add_paragraph()
                p.alignment = WD_ALIGN_PARAGRAPH.CENTER
                p.paragraph_format.space_before = Pt(6)
                p.paragraph_format.space_after = Pt(10)
                run = p.add_run(re.sub(r"[*`]", "", text_h))
                set_run_font(run, size=BODY_PT + 6, bold=True)
            else:
                h = doc.add_heading(level=min(level, 4))
                h.paragraph_format.space_before = Pt(8 if level <= 2 else 6)
                h.paragraph_format.space_after = Pt(3)
                h.paragraph_format.line_spacing = 1.0
                for run in h.runs:
                    run.text = ""
                add_inline(h, text_h, BODY_PT + (2.5 if level == 2 else 1.0), bold_all=True)
            i += 1
            continue
        if s.startswith(">"):
            quote(doc, s.lstrip("> ").strip())
            i += 1
            continue
        if re.match(r"^[-*]\s+", s):
            body_par(doc, "· " + re.sub(r"^[-*]\s+", "", s), indent=0.4)
            i += 1
            continue
        if re.match(r"^\d+\.\s+", s):
            body_par(doc, s, indent=0.4)
            i += 1
            continue
        body_par(doc, s)
        i += 1

    doc.save(dst)
    print(f"saved {dst}")


if __name__ == "__main__":
    if len(sys.argv) < 2:
        print(__doc__)
        raise SystemExit(1)
    main(sys.argv[1], sys.argv[1].replace(".md", ".docx"))