# -*- coding: utf-8 -*-
"""生成软著申请用《源程序清单》PDF（体彩投注记录管理系统 V1.0）。
- A4 纵向，每页严格 50 行有效代码行（剔除空行），前 30 页 + 后 30 页，共 60 页
- 页眉：软件名称 + 版本号 + 源程序清单；页脚：第 X 页 共 60 页（连续页码）
- ASCII 用 Consolas、中文用宋体，按实测字宽硬折行，杜绝自动换行
"""
from pathlib import Path
from reportlab.pdfgen import canvas
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont

SOFT_NAME = "体彩投注记录管理系统"
SOFT_VER = "V1.0"
LINES_PER_PAGE = 50
FRONT_PAGES = 30
BACK_PAGES = 30
FONT_SIZE = 9
MAX_W = 498.0            # 单行最大宽度（pt）
PAGE_W, PAGE_H = 595.28, 841.89
LEFT = 44
TOP_BASELINE = 782
LINE_STEP = 14.2

BE = Path(r"D:/project/sports_lottery_website_backend")
FE = Path(r"D:/project/sports_lottery_website_frontend")
OUT = BE / "软著材料" / f"源程序清单-{SOFT_NAME}{SOFT_VER}.pdf"

pdfmetrics.registerFont(TTFont("Consolas", r"C:\Windows\Fonts\consola.ttf"))
pdfmetrics.registerFont(TTFont("SimSun", r"C:\Windows\Fonts\simsun.ttc", subfontIndex=0))

def ch_w(ch: str) -> float:
    if ch == "\t":
        return 4 * pdfmetrics.stringWidth(" ", "Consolas", FONT_SIZE)
    if ord(ch) < 128:
        return pdfmetrics.stringWidth(ch, "Consolas", FONT_SIZE)
    return pdfmetrics.stringWidth(ch, "SimSun", FONT_SIZE)

def wrap(line: str):
    line = line.replace("\t", "    ").rstrip()
    if not line:
        return []
    out, cur, w = [], "", 0.0
    for ch in line:
        c = ch_w(ch)
        if w + c > MAX_W and cur:
            out.append(cur)
            cur, w = ch, c
        else:
            cur += ch
            w += c
    if cur:
        out.append(cur)
    return out

def collect_files():
    files = []
    # 后端：启动类优先，其余按路径排序
    java_dir = BE / "src/main/java"
    javas = sorted(java_dir.rglob("*.java"), key=lambda p: p.as_posix())
    app = [p for p in javas if p.name == "LotteryBackendApplication.java"]
    files += [p for p in app] + [p for p in javas if p not in app]
    files += sorted((BE / "src/main/resources/mapper").rglob("*.xml"), key=lambda p: p.as_posix())
    # 前端：入口 -> 路由 -> 状态 -> 工具 -> 组件 -> 页面
    fe_dir = FE / "src"
    order = ["main.ts", "App.vue", "env.d.ts", "assets/", "router/", "stores/", "utils/", "types/", "components/", "views/"]
    all_fe = [p for p in fe_dir.rglob("*") if p.is_file() and p.suffix in (".vue", ".ts", ".js", ".css")]

    def key(p: Path):
        rel = p.relative_to(fe_dir).as_posix()
        for i, pre in enumerate(order):
            if rel == pre or rel.startswith(pre):
                return (i, "0" if rel in ("main.ts", "App.vue") else rel)
        return (99, rel)

    files += sorted(all_fe, key=key)
    return files

def build_rows():
    rows = []
    stat = []
    for p in collect_files():
        if p.is_absolute():
            rel = p.relative_to(BE if str(p).startswith(str(BE)) else FE).as_posix()
        txt = p.read_text(encoding="utf-8-sig", errors="replace").splitlines()
        body = []
        for ln in txt:
            if not ln.strip():
                continue
            body.extend(wrap(ln))
        label = f"# ===== 源文件：{rel} （收录 {len(body)} 行） ====="
        rows.append((label, True))
        rows += [(seg, False) for seg in body]
        stat.append((rel, len(txt), len(body)))
    return rows, stat

def draw_line(c, text: str, x: float, y: float):
    cur = ""
    font = None
    for ch in text:
        f = "Consolas" if ord(ch) < 128 else "SimSun"
        if f != font and cur:
            c.setFont(font, FONT_SIZE)
            c.drawString(x, y, cur)
            x += pdfmetrics.stringWidth(cur, font, FONT_SIZE)
            cur = ""
        font = f
        cur += ch
    if cur:
        c.setFont(font, FONT_SIZE)
        c.drawString(x, y, cur)

def main():
    rows, stat = build_rows()
    total_pages = (len(rows) + LINES_PER_PAGE - 1) // LINES_PER_PAGE
    need = LINES_PER_PAGE * (FRONT_PAGES + BACK_PAGES)
    print(f"源文件 {len(stat)} 个，排版行 {len(rows)}，完整清单共 {total_pages} 页")
    assert len(rows) >= need, "源码总行数不足 60 页"
    front = rows[: LINES_PER_PAGE * FRONT_PAGES]
    back = rows[-LINES_PER_PAGE * BACK_PAGES:]
    pages = [front[i:i + LINES_PER_PAGE] for i in range(0, len(front), LINES_PER_PAGE)] + \
            [back[i:i + LINES_PER_PAGE] for i in range(0, len(back), LINES_PER_PAGE)]
    total_out = len(pages)

    OUT.parent.mkdir(parents=True, exist_ok=True)
    c = canvas.Canvas(str(OUT), pagesize=(PAGE_W, PAGE_H))
    c.setTitle(f"{SOFT_NAME} {SOFT_VER} 源程序清单")
    for pi, page in enumerate(pages, start=1):
        # 页眉
        c.setFont("SimSun", 10)
        header = f"{SOFT_NAME} {SOFT_VER}    源程序清单"
        c.drawCentredString(PAGE_W / 2, PAGE_H - 40, header)
        # 页码
        c.setFont("SimSun", 9)
        c.drawCentredString(PAGE_W / 2, 28, f"第 {pi} 页  共 {total_out} 页")
        # 正文 50 行
        for li, (text, _) in enumerate(page):
            draw_line(c, text, LEFT, TOP_BASELINE - li * LINE_STEP)
        c.showPage()
    c.save()
    print(f"已生成：{OUT}（{total_out} 页，每页 {LINES_PER_PAGE} 行）")

if __name__ == "__main__":
    main()
