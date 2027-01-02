# -*- coding: utf-8 -*-
"""把用户修改后的《体彩投注记录管理系统V1.0_说明书.docx》忠实排版为 PDF。
不依赖 Word/WPS COM：直接解析 docx 的段落、样式、图片、分页与页眉页脚，用 reportlab 复现版面。
- A4 纵向，页边距与页眉页脚位置沿用 docx 设置
- 封面不显示页眉页脚（对应 docx 的“首页不同”）
- 第 2 页起页眉「体彩投注记录管理系统 V1.0    软件说明书」+ 下划线，页脚「第 X 页  共 Y 页」
- 图片按 docx 中记录的显示尺寸原样嵌入（保持比例、不裁切）
"""
import io
from pathlib import Path

from docx import Document
from docx.oxml.ns import qn
from docx.table import Table
from reportlab.lib.colors import HexColor
from reportlab.lib.enums import TA_LEFT, TA_CENTER
from reportlab.lib.styles import ParagraphStyle
from reportlab.lib.units import cm
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.platypus import (BaseDocTemplate, Frame, PageTemplate, Paragraph,
                                Spacer, PageBreak, Image, KeepTogether)

BASE = Path(r"D:/project/sports_lottery_website_backend/软著材料")
DOCX = BASE / "体彩投注记录管理系统V1.0_说明书.docx"
OUT = BASE / "体彩投注记录管理系统V1.0_说明书.pdf"

pdfmetrics.registerFont(TTFont("YaHei", r"C:\Windows\Fonts\msyh.ttc", subfontIndex=0))
pdfmetrics.registerFont(TTFont("YaHei-Bold", r"C:\Windows\Fonts\msyhbd.ttc", subfontIndex=0))
pdfmetrics.registerFontFamily("YaHei", normal="YaHei", bold="YaHei-Bold")

HEADER_COLOR = HexColor("#808080")

def esc(s: str) -> str:
    return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

def run_markup(p, doc):
    """把 paragraph 的 run 拼成 reportlab 行内标记，保留粗体与换行。"""
    style_bold = bool(p.style.font.bold)
    style_size = p.style.font.size.pt if p.style.font.size else 10.5
    parts = []
    for r in p.runs:
        t = r.text
        if not t:
            continue
        t = esc(t).replace("\n", "<br/>").replace("\t", "    ")
        bold = r.font.bold if r.font.bold is not None else style_bold
        size = r.font.size.pt if r.font.size else style_size
        seg = f'<font size="{size}">{t}</font>'
        if bold:
            seg = f"<b>{seg}</b>"
        parts.append(seg)
    return "".join(parts), style_size

def para_style(p, doc, is_heading=False, default_align=TA_LEFT):
    pf = p.paragraph_format
    style_size = p.style.font.size.pt if p.style.font.size else 10.5
    size = style_size
    # 以首个非空 run 的实际字号为准（docx 中正文与标题 run 均为 12pt）
    for r in p.runs:
        if r.font.size:
            size = r.font.size.pt
            break
    ls = pf.line_spacing
    if isinstance(ls, float) or (ls is not None and not hasattr(ls, "pt")):
        leading = round(size * 1.32 * float(ls), 2)
    elif ls is not None:
        leading = ls.pt
    else:
        leading = round(size * 1.32, 2)

    align = default_align
    if p.alignment is not None:
        if int(p.alignment) == 1:
            align = TA_CENTER
        elif int(p.alignment) == 0:
            align = TA_LEFT

    sb = pf.space_before.pt if pf.space_before is not None else 0
    sa = pf.space_after.pt if pf.space_after is not None else 0
    fli = pf.first_line_indent.pt if pf.first_line_indent is not None else 0
    li = pf.left_indent.pt if pf.left_indent is not None else 0

    return ParagraphStyle(
        name="ps",
        fontName="YaHei",
        fontSize=size,
        leading=leading,
        alignment=align,
        spaceBefore=sb,
        spaceAfter=sa,
        firstLineIndent=fli,
        leftIndent=li,
        wordWrap="CJK",
        allowWidows=0,
        allowOrphans=0,
    )

def has_page_break_before(p) -> bool:
    pPr = p._p.find(qn("w:pPr"))
    if pPr is None:
        return False
    el = pPr.find(qn("w:pageBreakBefore"))
    if el is None:
        return False
    return el.get(qn("w:val")) in (None, "1", "true", "on")

def has_explicit_page_break(p) -> bool:
    for br in p._p.findall(".//" + qn("w:br")):
        if br.get(qn("w:type")) == "page":
            return True
    return False

def get_image_flowable(p, doc):
    blips = p._p.findall(".//" + qn("a:blip"))
    if not blips:
        return None
    extent = p._p.find(".//" + qn("wp:extent"))
    rid = blips[0].get(qn("r:embed"))
    blob = doc.part.related_parts[rid].blob
    w_pt = int(extent.get("cx")) / 12700.0
    h_pt = int(extent.get("cy")) / 12700.0
    return Image(io.BytesIO(blob), width=w_pt, height=h_pt, hAlign="CENTER")

def collect(doc):
    """按正文顺序收集 flowable 与分页信息。"""
    flow = []
    paras = doc.paragraphs
    i = 0
    n = len(paras)
    last_break = True  # 文档开头不额外分页
    while i < n:
        p = paras[i]
        img = get_image_flowable(p, doc)
        if img is not None:
            # 图片与紧随其后的图题放在一起，避免图题被分页拆开
            block = [Spacer(1, 4), img]
            nxt = paras[i + 1] if i + 1 < n else None
            caption_txt = nxt.text.strip() if nxt is not None else ""
            if nxt is not None and caption_txt.startswith("图 "):
                st = para_style(nxt, doc, default_align=TA_CENTER)
                block.append(Paragraph(esc(nxt.text), st))
                i += 1
            block.append(Spacer(1, 4))
            flow.append(KeepTogether(block))
            last_break = False
            i += 1
            continue

        text = p.text.strip()
        pbb = has_page_break_before(p)
        epb = has_explicit_page_break(p)

        if (pbb or epb) and not last_break:
            flow.append(PageBreak())
            last_break = True

        if not text:
            # 空白段落按原行高留白
            if not (pbb or epb):
                size = 12.0
                for r in p.runs:
                    if r.font.size:
                        size = r.font.size.pt
                        break
                pf = p.paragraph_format
                ls = pf.line_spacing if isinstance(pf.line_spacing, float) else 1.0
                sb = pf.space_before.pt if pf.space_before is not None else 0
                sa = pf.space_after.pt if pf.space_after is not None else 0
                flow.append(Spacer(1, size * 1.32 * ls + sb + sa))
                last_break = False
            i += 1
            continue

        mk, _ = run_markup(p, doc)
        style = para_style(p, doc)
        flow.append(Paragraph(mk, style))
        last_break = False
        i += 1
    return flow

def build(total_pages=None):
    doc = Document(str(DOCX))
    sec = doc.sections[0]
    W, H = sec.page_width.pt, sec.page_height.pt
    ml, mr = sec.left_margin.pt, sec.right_margin.pt
    mt, mb = sec.top_margin.pt, sec.bottom_margin.pt
    header_dist = sec.header_distance.pt
    footer_dist = sec.footer_distance.pt

    header_txt = sec.header.paragraphs[0].text.strip()
    # 页脚文字去掉静态占位数字，行内只保留「第 X 页  共 Y 页」结构
    footer_left = "第 "
    footer_mid = " 页  共 "
    footer_right = " 页"

    def on_page(canvas, doc_obj):
        page = doc_obj.page
        if page == 1:
            return
        canvas.saveState()
        # 页眉
        canvas.setFont("YaHei", 9)
        canvas.setFillColor(HexColor("#000000"))
        hy = H - header_dist - 2
        canvas.drawCentredString((ml + W - mr) / 2, hy, header_txt)
        canvas.setStrokeColor(HEADER_COLOR)
        canvas.setLineWidth(0.6)
        canvas.line(ml, hy - 5, W - mr, hy - 5)
        # 页脚
        total = total_pages if total_pages else "?"
        canvas.setFont("YaHei", 9)
        canvas.drawCentredString((ml + W - mr) / 2, footer_dist + 2,
                                 f"{footer_left}{page}{footer_mid}{total}{footer_right}")
        canvas.restoreState()

    frame = Frame(ml, mb, W - ml - mr, H - mt - mb, id="body",
                  leftPadding=0, rightPadding=0, topPadding=0, bottomPadding=0)
    tmp = io.BytesIO()
    d = BaseDocTemplate(tmp, pagesize=(W, H), leftMargin=ml, rightMargin=mr,
                        topMargin=mt, bottomMargin=mb,
                        title="体彩投注记录管理系统 V1.0 软件说明书",
                        author="体彩投注记录管理系统")
    d.addPageTemplates([PageTemplate(id="main", frames=[frame], onPage=on_page)])
    d.build(collect(Document(str(DOCX))))
    return d.page

def main():
    # 两遍排版：第一遍取总页数，第二遍写入“共 Y 页”
    pages = build(None)
    pages = build(pages)
    doc = Document(str(DOCX))
    sec = doc.sections[0]
    W, H = sec.page_width.pt, sec.page_height.pt
    ml, mr = sec.left_margin.pt, sec.right_margin.pt
    mt, mb = sec.top_margin.pt, sec.bottom_margin.pt
    header_dist = sec.header_distance.pt
    footer_dist = sec.footer_distance.pt
    header_txt = sec.header.paragraphs[0].text.strip()

    def on_page(canvas, doc_obj):
        page = doc_obj.page
        if page == 1:
            return
        canvas.saveState()
        canvas.setFont("YaHei", 9)
        canvas.setFillColor(HexColor("#000000"))
        hy = H - header_dist - 2
        canvas.drawCentredString((ml + W - mr) / 2, hy, header_txt)
        canvas.setStrokeColor(HEADER_COLOR)
        canvas.setLineWidth(0.6)
        canvas.line(ml, hy - 5, W - mr, hy - 5)
        canvas.setFont("YaHei", 9)
        canvas.drawCentredString((ml + W - mr) / 2, footer_dist + 2,
                                 f"第 {page} 页  共 {pages} 页")
        canvas.restoreState()

    frame = Frame(ml, mb, W - ml - mr, H - mt - mb, id="body",
                  leftPadding=0, rightPadding=0, topPadding=0, bottomPadding=0)
    d = BaseDocTemplate(str(OUT), pagesize=(W, H), leftMargin=ml, rightMargin=mr,
                        topMargin=mt, bottomMargin=mb,
                        title="体彩投注记录管理系统 V1.0 软件说明书",
                        author="体彩投注记录管理系统")
    d.addPageTemplates([PageTemplate(id="main", frames=[frame], onPage=on_page)])
    d.build(collect(Document(str(DOCX))))
    print(f"已生成：{OUT}（共 {pages} 页）")

if __name__ == "__main__":
    main()
