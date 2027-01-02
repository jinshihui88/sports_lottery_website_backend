# -*- coding: utf-8 -*-
"""软著说明书页面截图脚本：用本机 Edge 驱动 Playwright 逐页截图。
- 登录后按每页实际内容高度调整视口，保证页面内容完整、不被滚动区裁切
- 盈亏日历切换到有数据的 2026 年
"""
import sys
from pathlib import Path
from playwright.sync_api import sync_playwright

BASE = "http://localhost"
OUT = Path(r"D:/project/sports_lottery_website_backend/软著材料/截图")
OUT.mkdir(parents=True, exist_ok=True)

SHOTS = [
    ("01-登录", "/login"),
    ("02-注册", "/register"),
    ("03-仪表板", "/dashboard"),
    ("04-推荐记录", "/recommend-records"),
    ("05-投注记录", "/records"),
    ("06-一键结算", "/settle"),
    ("07-数据统计", "/statistics"),
    ("08-盈亏日历", "/calendar"),
    ("09-纪律复盘", "/review"),
    ("10-赔率画像", "/odds-profile"),
    ("11-跟单归因", "/attribution"),
    ("12-AI复盘教练", "/ai-coach"),
    ("13-个人资料", "/profile"),
]

def fit_height(pg):
    """按 .main-content 的滚动高度撑开视口，避免内容被裁切"""
    pg.set_viewport_size({"width": 1440, "height": 900})
    pg.wait_for_timeout(600)
    h = pg.evaluate("() => { const el = document.querySelector('.main-content'); return el ? el.scrollHeight : document.documentElement.scrollHeight; }")
    target = min(max(int(h) + 62, 900), 4000)
    pg.set_viewport_size({"width": 1440, "height": target})
    pg.wait_for_timeout(1500)
    return target

def main():
    only = sys.argv[1:] if len(sys.argv) > 1 else None
    with sync_playwright() as p:
        b = p.chromium.launch(channel="msedge")
        ctx = b.new_context(viewport={"width": 1440, "height": 900}, device_scale_factor=2, locale="zh-CN")
        pg = ctx.new_page()
        for name, path in SHOTS[:2]:
            if only and name not in only: continue
            pg.goto(BASE + path, wait_until="networkidle")
            pg.wait_for_timeout(1200)
            pg.screenshot(path=str(OUT / f"{name}.png"))
            print("shot", name)

        pg.goto(BASE + "/login", wait_until="networkidle")
        pg.wait_for_timeout(800)
        inputs = pg.locator("input")
        inputs.nth(0).fill("admin")
        inputs.nth(1).fill("123456")
        pg.locator("button").filter(has_text="登录").first.click()
        pg.wait_for_timeout(2500)
        print("login ->", pg.url)

        for name, path in SHOTS[2:]:
            if only and name not in only: continue
            pg.goto(BASE + path, wait_until="networkidle")
            pg.wait_for_timeout(2500)
            if path == "/calendar":
                try:
                    pg.locator(".el-date-editor input").first.click()
                    pg.wait_for_timeout(600)
                    pg.locator(".el-year-table td", has_text="2026").first.click()
                    pg.wait_for_timeout(2000)
                except Exception as e:
                    print("calendar year switch failed:", e)
            if path == "/attribution":
                pg.set_viewport_size({"width": 1440, "height": 900})
                pg.wait_for_timeout(1200)
                h = 900
            else:
                h = fit_height(pg)
            pg.screenshot(path=str(OUT / f"{name}.png"))
            print("shot", name, "height", h)
        b.close()

if __name__ == "__main__":
    main()
