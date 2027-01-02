# -*- coding: utf-8 -*-
"""生成《体彩投注记录管理系统 V1.0 软件说明书》Word 文档（含 13 个前端页面截图）。"""
from pathlib import Path
from docx import Document
from docx.shared import Pt, Cm, RGBColor
from docx.enum.text import WD_ALIGN_PARAGRAPH, WD_LINE_SPACING
from docx.enum.table import WD_TABLE_ALIGNMENT
from docx.oxml.ns import qn
from docx.oxml import OxmlElement
from PIL import Image

SOFT_NAME = "体彩投注记录管理系统"
SOFT_VER = "V1.0"
BASE = Path(r"D:/project/sports_lottery_website_backend/软著材料")
SHOT_DIR = BASE / "截图"
OUT = BASE / f"软件说明书-{SOFT_NAME}{SOFT_VER}.docx"

CN_BODY = "宋体"
CN_HEAD = "黑体"
EN_BODY = "Times New Roman"
BODY_PT = 10.5
LINE_PT = 17
IMG_MAX_W_CM = 14.2
IMG_MAX_H_CM = 11.5

def set_run_font(run, cn=CN_BODY, en=EN_BODY, size=BODY_PT, bold=False, color=None):
    run.font.name = en
    run.font.size = Pt(size)
    run.font.bold = bold
    if color:
        run.font.color.rgb = color
    rPr = run._element.get_or_add_rPr()
    rFonts = rPr.find(qn("w:rFonts"))
    if rFonts is None:
        rFonts = OxmlElement("w:rFonts")
        rPr.append(rFonts)
    rFonts.set(qn("w:ascii"), en)
    rFonts.set(qn("w:hAnsi"), en)
    rFonts.set(qn("w:eastAsia"), cn)

def style_font(style, cn, en, size, bold=False, color=RGBColor(0, 0, 0)):
    style.font.name = en
    style.font.size = Pt(size)
    style.font.bold = bold
    style.font.color.rgb = color
    rPr = style.element.get_or_add_rPr()
    rFonts = rPr.find(qn("w:rFonts"))
    if rFonts is None:
        rFonts = OxmlElement("w:rFonts")
        rPr.append(rFonts)
    rFonts.set(qn("w:ascii"), en)
    rFonts.set(qn("w:hAnsi"), en)
    rFonts.set(qn("w:eastAsia"), cn)

def add_field(paragraph, instr, size=9, cn=CN_BODY):
    run = paragraph.add_run()
    b = OxmlElement("w:fldChar"); b.set(qn("w:fldCharType"), "begin"); b.set(qn("w:dirty"), "true")
    i = OxmlElement("w:instrText"); i.set(qn("xml:space"), "preserve"); i.text = instr
    s = OxmlElement("w:fldChar"); s.set(qn("w:fldCharType"), "separate")
    t = OxmlElement("w:t"); t.text = "1"
    e = OxmlElement("w:fldChar"); e.set(qn("w:fldCharType"), "end")
    for el in (b, i, s, t, e):
        run._r.append(el)
    set_run_font(run, cn=cn, en=EN_BODY, size=size)

def p_border_bottom(paragraph):
    pPr = paragraph._p.get_or_add_pPr()
    pBdr = OxmlElement("w:pBdr")
    bottom = OxmlElement("w:bottom")
    bottom.set(qn("w:val"), "single")
    bottom.set(qn("w:sz"), "6")
    bottom.set(qn("w:space"), "1")
    bottom.set(qn("w:color"), "808080")
    pBdr.append(bottom)
    pPr.append(pBdr)

def setup_doc():
    doc = Document()
    sec = doc.sections[0]
    sec.page_width, sec.page_height = Cm(21), Cm(29.7)
    sec.top_margin, sec.bottom_margin = Cm(2.2), Cm(1.9)
    sec.left_margin, sec.right_margin = Cm(2.0), Cm(2.0)
    sec.header_distance, sec.footer_distance = Cm(1.0), Cm(0.9)
    sec.different_first_page_header_footer = True

    # 正文样式
    normal = doc.styles["Normal"]
    style_font(normal, CN_BODY, EN_BODY, BODY_PT)
    pf = normal.paragraph_format
    pf.line_spacing_rule = WD_LINE_SPACING.EXACTLY
    pf.line_spacing = Pt(LINE_PT)
    pf.space_before = Pt(0)
    pf.space_after = Pt(0)

    # 标题样式
    h1 = doc.styles["Heading 1"]
    style_font(h1, CN_HEAD, EN_BODY, 15, bold=True)
    h1.paragraph_format.space_before = Pt(10)
    h1.paragraph_format.space_after = Pt(6)
    h1.paragraph_format.line_spacing = Pt(24)
    h2 = doc.styles["Heading 2"]
    style_font(h2, CN_HEAD, EN_BODY, 12.5, bold=True)
    h2.paragraph_format.space_before = Pt(8)
    h2.paragraph_format.space_after = Pt(4)
    h2.paragraph_format.line_spacing = Pt(20)
    h2.paragraph_format.keep_with_next = True

    # 页眉（第 2 页起）
    hp = sec.header.paragraphs[0]
    hp.alignment = WD_ALIGN_PARAGRAPH.CENTER
    hp.paragraph_format.space_after = Pt(0)
    r = hp.add_run(f"{SOFT_NAME} {SOFT_VER}    软件说明书")
    set_run_font(r, cn=CN_BODY, en=EN_BODY, size=9)
    p_border_bottom(hp)

    # 页脚（第 2 页起）
    fp = sec.footer.paragraphs[0]
    fp.alignment = WD_ALIGN_PARAGRAPH.CENTER
    fp.paragraph_format.space_before = Pt(0)
    r = fp.add_run("第 "); set_run_font(r, size=9)
    add_field(fp, "PAGE", 9)
    r = fp.add_run(" 页  共 "); set_run_font(r, size=9)
    add_field(fp, "NUMPAGES", 9)
    r = fp.add_run(" 页"); set_run_font(r, size=9)

    # 封面页页眉页脚留空
    sec.first_page_header.paragraphs[0].text = ""
    sec.first_page_footer.paragraphs[0].text = ""
    return doc

def add_p(doc, text, indent=True, size=BODY_PT, bold=False, align=None, space_before=0, space_after=0):
    p = doc.add_paragraph()
    pf = p.paragraph_format
    pf.line_spacing_rule = WD_LINE_SPACING.EXACTLY
    pf.line_spacing = Pt(LINE_PT)
    if indent:
        pf.first_line_indent = Pt(size * 2)
    pf.space_before = Pt(space_before)
    pf.space_after = Pt(space_after)
    if align is not None:
        p.alignment = align
    r = p.add_run(text)
    set_run_font(r, size=size, bold=bold)
    return p

def add_bullets(doc, items):
    for i, it in enumerate(items, start=1):
        p = doc.add_paragraph()
        pf = p.paragraph_format
        pf.line_spacing_rule = WD_LINE_SPACING.EXACTLY
        pf.line_spacing = Pt(LINE_PT)
        pf.left_indent = Pt(BODY_PT * 2)
        pf.first_line_indent = Pt(-BODY_PT * 1.2)
        r = p.add_run(f"（{i}）{it}")
        set_run_font(r)

def add_image(doc, filename, caption):
    path = SHOT_DIR / filename
    with Image.open(path) as im:
        w, h = im.size
    width_cm = IMG_MAX_W_CM
    height_cm = width_cm * h / w
    if height_cm > IMG_MAX_H_CM:
        height_cm = IMG_MAX_H_CM
        width_cm = height_cm * w / h
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    pf = p.paragraph_format
    # 关键：Normal 样式为固定行距 17pt，图片段落必须改回单倍/自动行距，否则 Word 会按行高把图片裁切
    pf.line_spacing_rule = WD_LINE_SPACING.SINGLE
    pf.line_spacing = 1.0
    pf.space_before = Pt(4)
    pf.space_after = Pt(2)
    pf.keep_with_next = True
    pf.first_line_indent = Pt(0)
    p.add_run().add_picture(str(path), width=Cm(width_cm), height=Cm(height_cm))
    cp = doc.add_paragraph()
    cp.alignment = WD_ALIGN_PARAGRAPH.CENTER
    cp.paragraph_format.space_after = Pt(4)
    r = cp.add_run(caption)
    set_run_font(r, size=9, color=RGBColor(0x59, 0x59, 0x59))
    return width_cm, height_cm

def page_break(doc):
    doc.add_page_break()

# ---------------- 文档内容 ----------------
def build():
    doc = setup_doc()

    # ===== 封面 =====
    for _ in range(5):
        add_p(doc, "", indent=False)
    p = add_p(doc, SOFT_NAME, indent=False, size=26, bold=True, align=WD_ALIGN_PARAGRAPH.CENTER)
    for r in p.runs:
        set_run_font(r, cn=CN_HEAD, en=EN_BODY, size=26, bold=True)
    p = doc.add_paragraph(); p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    p.paragraph_format.space_before = Pt(18)
    r = p.add_run("软 件 说 明 书"); set_run_font(r, cn=CN_HEAD, size=22, bold=True)
    for _ in range(8):
        add_p(doc, "", indent=False)
    for txt in (f"版 本 号：{SOFT_VER}", "软件类别：人工智能软件", "编制日期：2027 年 1 月"):
        pp = doc.add_paragraph(); pp.alignment = WD_ALIGN_PARAGRAPH.CENTER
        pp.paragraph_format.line_spacing = Pt(26)
        rr = pp.add_run(txt); set_run_font(rr, size=13)
    page_break(doc)

    # ===== 1 软件概述 =====
    doc.add_heading("1 软件概述", level=1)
    doc.add_heading("1.1 编写目的", level=2)
    add_p(doc, "本说明书用于说明《体彩投注记录管理系统 V1.0》（以下简称“本软件”）的运行环境、安装部署方法、主要功能与操作流程以及技术特点，为软件著作权登记、用户使用与运维管理提供依据。")
    doc.add_heading("1.2 软件简介", level=2)
    add_p(doc, "本软件是一款面向体育彩票投注者的投注记录管理与复盘分析系统，采用前后端分离架构。系统帮助用户统一记录投注与推荐信息，自动完成开奖结算与盈亏统计，并通过纪律复盘、赔率画像、跟单归因与 AI 复盘教练等功能，辅助用户形成理性、可复盘的投注习惯。")
    add_p(doc, "本软件由服务端与 Web 客户端两部分组成：服务端基于 Spring Boot、MyBatis-Plus、MySQL 与 Redis 实现用户认证、投注与推荐数据管理、统计分析及 AI 复盘能力；客户端基于 Vue 3、TypeScript、Element Plus 与 ECharts 实现页面交互与数据可视化，用户通过浏览器访问即可使用，无需安装专用客户端。")
    doc.add_heading("1.3 主要功能", level=2)
    add_p(doc, "本软件包含用户管理、投注记录管理、推荐记录管理、一键结算、数据统计、盈亏日历、纪律复盘、赔率画像、跟单归因、AI 复盘教练和系统设置等功能，各功能模块说明如下：")
    add_bullets(doc, [
        "用户管理：支持用户注册、登录、个人资料维护与密码修改，基于 JWT 实现无状态身份认证和用户级数据隔离，每位用户仅能访问本人数据。",
        "投注记录管理：支持投注记录的新增、批量添加、编辑、删除、导出与分页查询，登记日期、运动类型、联赛、对阵、投注类型、投注选项、投注金额、赔率、结果及复盘信息等字段，并可按日期、运动类型、联赛、投注类型、投注结果等条件筛选。",
        "推荐记录管理：记录推荐日期、比赛信息、推荐结果与推荐人，支持条件查询、新增、编辑与删除，为跟单归因提供数据基础。",
        "一键结算：根据待开奖记录选择中奖、未中奖或走水，自动计算净赢利并支持手工调整，可批量确认结算。",
        "数据统计：统计投注次数、投注金额、中奖金额、胜率、净收益与投资回报率等指标，提供投注趋势、类型分布、联赛胜率、投注时间分布及明细数据表。",
        "盈亏日历：以年度热力图展示每日盈亏，统计盈利天数、亏损天数、连红连黑与最佳最差单日，支持查看当日明细并生成年度投注报告海报。",
        "纪律复盘：从计划性、克制力、追单控制、信心校准、记录完整度五个维度计算纪律评分，生成雷达图、复盘洞察及按投注理由、信心等级的统计。",
        "赔率画像：以散点图展示赔率与胜率关系及盈亏平衡线，按赔率区间统计样本量、实际胜率、平衡胜率、ROI 与净收益，标注长期盈利或亏损区间。",
        "跟单归因：基于推荐日期与对阵匹配推荐与投注记录，生成推荐人排行榜、收益归因、回测曲线与跟单偏差分析明细。",
        "AI 复盘教练：基于用户历史投注数据生成结构化复盘报告，包含亮点、问题诊断、改进建议与风险提示，并支持围绕报告继续追问对话。",
        "系统设置：支持资金守卫规则（本金、单注上限、单日止损、单周止损、连亏冷静期）、默认投注金额与常用投注类型等偏好配置，以及数据备份导出与账户注销。",
    ])
    doc.add_heading("1.4 系统角色与业务流程", level=2)
    add_p(doc, "本软件面向个人用户使用，不设多角色权限体系，所有业务数据按用户标识隔离。典型使用流程为：用户注册并登录后，在“个人资料”中配置本金与资金守卫规则；在“投注记录”中录入投注信息，在“推荐记录”中登记关注的推荐来源；赛事结束后在“一键结算”中完成结算；随后通过“仪表板”“数据统计”“盈亏日历”“纪律复盘”“赔率画像”“跟单归因”查看统计与分析结果，并可在“AI 复盘教练”中生成阶段性复盘报告与追问。")

    # ===== 2 运行环境 =====
    doc.add_heading("2 运行环境", level=1)
    doc.add_heading("2.1 硬件环境", level=2)
    add_p(doc, "开发环境：通用 PC，推荐 Intel i5 及以上处理器、16GB 内存、512GB 硬盘。")
    add_p(doc, "运行环境：服务端推荐 4 核 CPU、8GB 内存及以上，硬盘可用空间不少于 20GB；客户端为可运行现代浏览器的通用 PC。")
    doc.add_heading("2.2 软件环境", level=2)
    add_p(doc, "服务端运行环境：Linux 操作系统（兼容 CentOS、Rocky Linux 等主流发行版）或 Windows，JDK 17 及以上版本，MySQL 8.0 数据库，Redis 缓存服务，可选 Nginx 作为静态资源与反向代理服务。")
    add_p(doc, "客户端运行环境：Windows、macOS 等操作系统，Chrome、Edge 等主流浏览器。")
    add_p(doc, "开发环境：IntelliJ IDEA、JDK 17、Maven、Node.js、Vite、Git；前端构建依赖 Node.js 16 及以上版本。")
    doc.add_heading("2.3 网络与端口", level=2)
    add_p(doc, "系统采用浏览器/服务器（B/S）模式，客户端通过 HTTP 协议访问前端页面，前端通过 REST 接口访问服务端。默认配置下前端开发服务端口为 80，服务端端口为 49152，接口统一前缀为 /api；如需使用 AI 复盘教练功能，服务端需能够访问 DeepSeek 开放平台接口，并通过环境变量 DEEPSEEK_API_KEY 提供访问密钥。")

    # ===== 3 安装与部署 =====
    doc.add_heading("3 安装与部署", level=1)
    doc.add_heading("3.1 数据库与服务依赖准备", level=2)
    add_p(doc, "部署前需准备 MySQL 8.0 与 Redis 服务，创建业务数据库，并依次执行项目 sql 目录下的 schema.sql、ai_review.sql、ai_chat_message.sql 脚本完成数据表初始化。系统使用的主要数据表包括用户表（user）、投注记录表（betting_record）、推荐记录表（recommend_record）、用户设置表（user_setting）、字典类型表（sys_dict_type）、字典数据表（sys_dict_data）、AI 复盘报告表（ai_review）与 AI 对话消息表（ai_chat_message）。")
    doc.add_heading("3.2 服务端部署", level=2)
    add_bullets(doc, [
        "在服务端安装 JDK 17 与 Maven，进入后端工程根目录，执行 mvn clean package 编译打包，生成可执行的 Spring Boot JAR 包。",
        "在 application-dev.yml 或 application-pro.yml 中配置数据库连接、Redis 连接与 JWT 密钥；AI 功能通过环境变量 DEEPSEEK_API_KEY 配置模型访问密钥，严禁在配置文件中硬编码密钥。",
        "执行 java -jar lottery-backend-1.0.0.jar --spring.profiles.active=pro 启动服务端，默认监听 49152 端口；服务启动后可通过 /swagger-ui.html 查看接口文档并验证服务状态。",
    ])
    doc.add_heading("3.3 客户端部署", level=2)
    add_bullets(doc, [
        "在前端工程根目录执行 npm install 安装依赖，执行 npm run dev 启动开发服务，或执行 npm run build 生成 dist 静态资源目录。",
        "将 dist 目录部署至 Nginx 等静态资源服务器，配置前端路由回退至 index.html，并将接口地址指向服务端 /api 路径。",
        "使用浏览器访问前端地址，首次使用先注册账户，再使用用户名和密码登录系统。",
    ])
    doc.add_heading("3.4 配置说明", level=2)
    add_p(doc, "系统配置分为服务端配置与客户端配置。服务端配置包括服务端口、MySQL 数据源、Redis 连接、JWT 密钥及有效期、AI 模型名称与超时时间、AI 接口限流阈值（复盘生成默认每小时 10 次、对话默认每分钟 20 次）等；客户端通过环境变量 VITE_API_BASE_URL 指定服务端接口基础地址。所有敏感配置均应通过环境变量或部署平台注入。")
    doc.add_heading("3.5 卸载与停用", level=2)
    add_p(doc, "停止服务端 Java 进程及前端静态资源服务，删除部署目录与静态资源文件即可完成卸载；如不再使用，可在数据库中删除本软件创建的数据库及数据表。卸载前建议在“个人资料”中导出个人数据备份，避免数据丢失。")

    # ===== 4 功能使用说明 =====
    page_break(doc)
    doc.add_heading("4 功能使用说明", level=1)
    add_p(doc, "本软件前端共包含登录、注册及 11 个业务页面。以下按用户使用顺序逐一说明各页面的功能与操作方法，并附页面截图。")

    sections = [
        ("4.1 登录页面", "01-登录.png", "图 4-1 登录页面",
         "登录页面是系统的入口。页面左侧展示系统名称“体彩投注记录”及“智能数据分析”“详细记录管理”“投注趋势统计”三项产品特性，右侧为登录表单。",
         ["在“请输入用户名”输入框中填写已注册的用户名。",
          "在“请输入密码”输入框中填写登录密码。",
          "点击“立即登录”按钮完成登录，校验通过后进入仪表板页面。",
          "尚未注册的用户可点击“立即注册”链接跳转至注册页面。"],
         "登录成功后，服务端返回 JWT 令牌并保存于浏览器本地存储，后续请求通过 Authorization 请求头携带令牌；未登录访问业务页面时，路由守卫会自动跳转至登录页。"),
        ("4.2 注册页面", "02-注册.png", "图 4-2 注册页面",
         "注册页面用于创建新账户，页面右侧为注册表单，左侧品牌区域与登录页面保持一致。",
         ["依次填写用户名（3 至 20 个字符）、邮箱地址、密码（6 至 20 个字符）与确认密码。",
          "点击“立即注册”按钮提交注册信息，系统校验用户名唯一性与两次密码一致性。",
          "注册成功后跳转至登录页面，使用新账户登录即可。",
          "已有账户可点击“立即登录”返回登录页面。"],
         "用户密码采用 BCrypt 算法加密后存储，系统不保存明文密码；新注册用户首次登录后可在“个人资料”中完善头像、偏好设置与资金守卫规则。"),
        ("4.3 仪表板", "03-仪表板.png", "图 4-3 仪表板页面",
         "仪表板是登录后的默认首页，用于集中展示用户的核心投注指标、资金风险状态与近期投注走势。",
         ["顶部四张统计卡片分别展示总投注次数、总投注金额、总中奖金额与净收益。",
          "“资金守卫·风险仪表盘”展示当前回撤、最大回撤（MDD）、当前连亏/连盈、距单日止损线和距单周止损线，并根据规则给出风险提示，点击“调整规则”可跳转至个人设置。",
          "“投注趋势”以折线图展示投注金额、中奖金额与净收益随时间的变化，可通过右上角下拉框切换统计区间；“投注类型分布”以环形图展示各投注类型的占比。",
          "“最近投注记录”列出最近的投注明细，点击“查看全部”进入投注记录页面；页面右上角提供“添加记录”“待结算”“刷新数据”快捷入口。"],
         "净收益按中奖金额减去投注金额计算，盈亏与回撤指标根据已结算记录实时汇总；红色表示盈利或正数，绿色表示亏损或负数，符合国内习惯。"),
        ("4.4 推荐记录", "04-推荐记录.png", "图 4-4 推荐记录页面",
         "推荐记录页面用于登记外部推荐信息，便于后续与本人实际投注进行对照和归因分析。",
         ["顶部提供推荐日期、比赛信息、推荐人三个查询条件，点击“查询”筛选记录，点击“重置”清空条件。",
          "点击“新增记录”打开录入对话框，填写推荐日期、比赛信息、推荐结果与推荐人后保存。",
          "表格展示日期、比赛、推荐结果、推荐人、结果与操作列，结果以“成功”“失败”标签标识；每行可执行“编辑”或“删除”。",
          "列表底部分页控件支持切换每页条数与页码。"],
         "推荐记录与投注记录的匹配依据为推荐日期加比赛对阵，并配合投注理由中的“跟单”标识，匹配结果用于跟单归因页面的统计。"),
        ("4.5 投注记录", "05-投注记录.png", "图 4-5 投注记录页面",
         "投注记录页面是系统的核心数据管理页面，用于维护用户的全部投注明细。",
         ["筛选区支持按日期范围、运动类型（足球、篮球）、联赛、投注类型（胜平负、让球、大小球、比分、总进球等）与投注结果进行组合查询，点击“查询”或“重置”执行操作。",
          "操作区提供“新增记录”“批量添加”“导出数据”与“待结算”按钮，分别用于单条录入、批量录入、导出数据文件与查看待开奖记录。",
          "表格列包括日期、运动类型、联赛、对阵、投注类型、投注选项、投注金额、赔率、结果、盈亏与操作；中奖行与未中奖行使用不同底色区分，每行可编辑或删除。",
          "底部分页控件展示总条数并支持翻页，默认每页 10 条。"],
         "投注记录支持登记投注理由、信心等级、是否计划内投注、风险覆盖标记等复盘字段，这些字段是纪律复盘与 AI 复盘教练分析的数据来源。"),
        ("4.6 一键结算", "06-一键结算.png", "图 4-6 一键结算页面",
         "一键结算页面用于对待开奖的投注记录批量确认结果并自动计算盈亏，页面顶部显示当前待结算记录数量。",
         ["待开奖记录按日期分组展示，每条记录显示联赛/对阵、玩法/选项、赔率与投注额。",
          "为每条记录选择结算结果（中奖、未中奖或走水），中奖时可填写比分并核对或调整系统自动计算的净赢利。",
          "支持“全部设为未中奖”“全部设为走水”“清空选择”等批量操作，确认无误后提交完成结算。",
          "页面提供“去录入投注”入口；当没有待结算记录时显示空状态提示“暂无待结算记录，所有投注都已结算”。"],
         "中奖净赢利按“投注金额 ×（赔率 − 1）”自动计算并允许手动调整；未中奖扣除投注额，走水不计盈亏；比分仅作留档与结果建议。"),
        ("4.7 数据统计", "07-数据统计.png", "图 4-7 数据统计页面",
         "数据统计页面对历史投注数据进行多维度汇总分析，帮助用户了解整体投注表现。",
         ["顶部四张指标卡展示总投注次数、总投注金额、胜率与净收益，并列出中奖次数、未中奖次数、平均投注金额与投资回报率等辅助指标。",
          "“投注趋势分析”支持在金额、次数、盈亏三种口径间切换，以折线图展示指标随时间的变化；“投注类型分布”以环形图展示不同投注类型的占比。",
          "“联赛胜率分析”以柱状图对比各联赛的胜率，“投注时间分布”统计不同时间段的投注次数。",
          "页面下方提供详细分析数据表，可按全部时间筛选，并按投注类型、联赛查看投注次数、投注金额、中奖次数、中奖金额、净收益、ROI、平均赔率与最佳单日等明细数据。"],
         "所有统计指标均由服务端根据当前用户已结算的投注记录实时计算，不同用户之间的数据相互隔离。"),
        ("4.8 盈亏日历", "08-盈亏日历.png", "图 4-8 盈亏日历页面",
         "盈亏日历页面以年度热力图的形式展示每日盈亏分布，直观呈现全年的投注节奏与收益情况。",
         ["页面顶部可通过年份选择器切换年份，点击“刷新”重新加载该年度数据；默认展示当前年份。",
          "统计卡片展示年度净收益、盈利天数、亏损天数、最佳单日、最差单日，以及当前连红、最长连红、当前连黑、最长连黑等指标。",
          "“每日盈亏热力图”按月份与星期排列全年日期，颜色越深表示当日盈亏金额越大，盈利为红色、亏损为绿色、持平与无投注为灰色。",
          "点击有投注的日期可查看当日投注明细（含投注额、玩法、赔率、结果与盈亏）；点击“生成年度投注报告”可生成年度投注报告长图海报。"],
         "热力图数据来源于按日汇总的投注统计接口，年度统计口径与数据统计页面保持一致，确保各页面数据相互印证。"),
        ("4.9 纪律复盘", "09-纪律复盘.png", "图 4-9 纪律复盘页面",
         "纪律复盘页面从投注行为角度评估用户的执行纪律，帮助识别计划外投注、追单、超额等不良习惯。",
         ["左侧环形图展示综合纪律评分（满分 100 分）及等级评价，并显示投注总笔数与已填复盘信息数量。",
          "右侧“五维纪律画像”以雷达图展示计划性、克制力、追单控制、信心校准、记录完整度五个维度的得分及各自说明。",
          "“复盘洞察”根据当前投注记录自动生成改进提示，未填写复盘信息的记录会提示补录并提供“去补录”入口。",
          "页面下方按投注理由、按信心等级统计各分类的投注笔数、投注额、胜率与净收益，用于判断哪种出手依据更可靠、信心与胜率是否匹配。"],
         "纪律评分由服务端规则模型计算：计划性依据是否标注计划内投注，克制力依据单日投注笔数与金额，追单控制依据未中奖后是否追加金额，信心校准与记录完整度依据复盘字段填报情况。"),
        ("4.10 赔率画像", "10-赔率画像.png", "图 4-10 赔率画像页面",
         "赔率画像页面从赔率与胜率的关系出发，判断用户的投注是否存在价值优势。",
         ["顶部指标卡展示有效样本数、平均赔率、整体 ROI 与盈利场次占比。",
          "“赔率—胜率散点图”中每个气泡代表一笔投注，气泡大小代表投注金额，红色为盈利、绿色为亏损；蓝色虚线为盈亏平衡线（1/赔率），气泡位于平衡线上方表示实际胜率高于理论要求。",
          "“赔率区间画像”表格按赔率区间统计样本量、平均赔率、实际胜率、平衡胜率、ROI、净收益与区间判断，实际胜率低于平衡胜率的区间标注为长期亏损。",
          "“赔率洞察”区域以文字总结用户的优势赔率区间与需要警惕的区间，点击“刷新数据”可重新计算。"],
         "该页面仅基于用户个人历史投注记录统计，用于复盘与记录辅助，不构成任何投注建议。"),
        ("4.11 跟单归因", "11-跟单归因.png", "图 4-11 跟单归因页面",
         "跟单归因页面按推荐人维度统计推荐准确率与模拟收益，并将实际盈亏拆分为跟单盈亏与自选盈亏。",
         ["“跟单洞察”以文字总结胜率最高的推荐人、跟单与自选盈亏对比、偏差场次数量等核心结论。",
          "“推荐人排行榜”展示各推荐人的推荐场次、胜率、最长连红/连黑、模拟累计收益、模拟 ROI 与近 30 天趋势。",
          "“收益归因”展示总盈亏等于跟单盈亏加自选盈亏的构成；“「只跟某人」回测曲线”对比各推荐人固定跟注与实际投注的累计收益。",
          "“跟单偏差分析”明细表列出每场推荐与投注的匹配结果、偏差类型与说明，点击“刷新数据”重新统计。"],
         "推荐人模拟收益按每场固定跟 100 元、成功加 100 元、失败减 100 元估算；跟单匹配依据推荐日期加比赛对阵，并结合投注理由“跟单”标识；样本不足的推荐人不直接展示收益排名。"),
        ("4.12 AI 复盘教练", "12-AI复盘教练.png", "图 4-12 AI 复盘教练页面",
         "AI 复盘教练页面基于用户历史投注数据自动生成阶段性复盘报告，并支持围绕报告进行追问对话。",
         ["页面顶部可选择复盘区间（如全部时间），点击“生成 AI 复盘”开始生成；生成过程采用流式输出，实时展示当前阶段与已接收字数。",
          "“AI 复盘报告”展示报告标题、样本笔数、投注金额、净收益、胜率、模型名称与生成时间，正文包含做得好的地方、问题诊断（含数据依据与改进建议）、风险提示与行动建议。",
          "右侧“复盘历史”列出历史报告，点击可切换查看；下方“复盘会看什么”说明报告的分析维度，包括区间盈亏、纪律评分、资金守卫、赔率区间与跟单归因等。",
          "在报告下方输入问题可继续追问，系统结合当前报告与统计快照回答并保存对话历史。"],
         "所有统计指标由服务端先行计算生成快照，大模型仅基于快照进行解释与分析，避免虚构数据；AI 内容由 DeepSeek 生成，仅用于复盘与纪律分析，不预测比赛结果，也不构成投注建议。"),
        ("4.13 个人资料", "13-个人资料.png", "图 4-13 个人资料页面",
         "个人资料页面用于维护用户基本信息、查看个人投注统计，并配置偏好、通知、安全与资金守卫规则。",
         ["左侧“基本信息”展示头像、用户名、邮箱、注册时间与最后登录时间，点击“更换头像”可上传或选择头像，点击“编辑资料”可修改个人资料；“投注统计”汇总总投注次数、总投注金额、总中奖金额与净收益。",
          "右侧“个人设置”包含偏好设置、通知设置与安全设置三个页签：偏好设置可配置默认投注金额、常用联赛、常用投注类型、数据展示模式（简洁/详细）；通知设置可开启每周投注统计报告与每月投注分析报告；安全设置可修改登录密码。",
          "“资金守卫规则”可设置本金、单注上限（占本金百分比）、单日止损、单周止损与连亏冷静期，保存后立即生效并用于仪表板风控计算。",
          "页面还提供创建数据备份文件、导出个人数据与注销账户功能。"],
         "资金守卫规则用于录入投注时的实时校验与仪表板风险提示，其中单周止损不得小于单日止损；修改密码需验证原密码，注销账户属于高风险操作需二次确认。"),
    ]

    for title, img, cap, intro, ops, note in sections:
        h = doc.add_heading(title, level=2)
        h.paragraph_format.page_break_before = True
        add_p(doc, intro)
        add_image(doc, img, cap)
        add_p(doc, "操作说明：", indent=False, bold=True)
        add_bullets(doc, ops)
        add_p(doc, note)

    # ===== 5 技术特点 =====
    page_break(doc)
    doc.add_heading("5 技术特点", level=1)
    doc.add_heading("5.1 前后端分离的技术架构", level=2)
    add_p(doc, "服务端采用 Spring Boot 4.0.9 与 Java 17 构建，使用 MyBatis-Plus 3.5.17 访问 MySQL 8.0 数据库，使用 Redis 缓存登录状态与 AI 接口限流计数，通过 springdoc-openapi 提供在线接口文档；客户端采用 Vue 3、TypeScript 与 Vite 5 构建单页应用，使用 Element Plus 组件库、Pinia 状态管理、Vue Router 路由与 ECharts 图表库。前后端通过 RESTful 接口通信，职责清晰，便于独立部署与扩展。")
    doc.add_heading("5.2 安全与数据隔离", level=2)
    add_p(doc, "系统采用 Spring Security 与 JWT 实现无状态认证，密码使用 BCrypt 加密存储；所有业务接口均从令牌中解析当前用户标识，并在数据查询与写入时按用户标识过滤，确保用户只能访问本人数据。系统对注册、登录等接口进行参数校验，统一使用 Result 结构封装响应并使用全局异常处理返回错误信息；接口文档与健康检查路径按需放行，其余接口均需认证后访问。")
    doc.add_heading("5.3 规则化的统计分析与风险控制", level=2)
    add_p(doc, "系统将投注结算、盈亏统计、资金守卫、纪律评分、赔率画像与跟单归因等业务规则全部沉淀在服务端实现，前端仅负责展示与交互，保证不同页面之间的统计口径一致。资金守卫基于回撤、连亏、单日与单周止损等指标实时给出风险提示；纪律复盘通过五维规则模型量化用户的投注纪律；赔率画像通过盈亏平衡线判断赔率区间的价值；跟单归因通过推荐日期与对阵的匹配规则还原跟单盈亏与自选盈亏。")
    doc.add_heading("5.4 AI 复盘与流式交互", level=2)
    add_p(doc, "AI 复盘教练通过服务端聚合区间统计、纪律评分、风险指标、赔率区间与跟单归因等数据生成结构化快照，再调用 DeepSeek 大模型生成复盘报告与追问回答，避免大模型直接访问原始数据产生幻觉。报告生成与对话均采用 SSE 流式输出，前端通过 ReadableStream 逐段接收并实时渲染进度；系统使用 Redis 实现固定窗口限流，防止接口被频繁调用，并对对话消息、历史报告进行持久化管理。")
    doc.add_heading("5.5 良好的可维护性与可扩展性", level=2)
    add_p(doc, "系统按照 Controller、Service、Mapper 分层组织代码，统一异常处理、统一响应结构与统一分页约定；数据库字段、实体、DTO 与 VO 分层清晰，字典数据支持动态配置。前端按页面与组件拆分，工具方法独立封装，路由与菜单集中配置，新增统计页面或分析维度时无需改动整体架构。")

    # ===== 6 版本信息 =====
    doc.add_heading("6 版本信息", level=1)
    add_p(doc, "本说明书对应软件版本为 V1.0，软件基本信息如下表所示。")
    rows = [
        ("软件全称", SOFT_NAME),
        ("软件简称", "无"),
        ("版本号", SOFT_VER),
        ("开发方式", "独立开发"),
        ("权利取得方式", "原始取得"),
        ("发表状态", "未发表"),
        ("编程语言", "Java、TypeScript、JavaScript、HTML、CSS"),
        ("源程序量", "19253 行"),
        ("开发硬件环境", "通用PC（Intel i5及以上，16GB内存，512GB硬盘）"),
        ("运行硬件环境", "服务器：4核CPU、8GB内存及以上；客户端：通用PC"),
        ("开发操作系统", "Windows 10/11（64位）"),
        ("开发工具", "IntelliJ IDEA、JDK 17、Maven、Node.js、Vite、Git"),
        ("运行平台", "服务端：Linux（含CentOS）；客户端：主流浏览器"),
        ("支撑环境", "JDK 17、MySQL 8.0、Redis、Nginx、Chrome/Edge浏览器"),
        ("技术特点类别", "人工智能软件"),
    ]
    table = doc.add_table(rows=len(rows), cols=2)
    table.style = "Table Grid"
    table.alignment = WD_TABLE_ALIGNMENT.CENTER
    for i, (k, v) in enumerate(rows):
        c0, c1 = table.rows[i].cells
        c0.width, c1.width = Cm(4.2), Cm(12.8)
        for cell, txt, bold in ((c0, k, True), (c1, v, False)):
            cell.text = ""
            para = cell.paragraphs[0]
            para.paragraph_format.space_before = Pt(2)
            para.paragraph_format.space_after = Pt(2)
            para.paragraph_format.line_spacing = Pt(15)
            run = para.add_run(txt)
            set_run_font(run, size=10, bold=bold)

    doc.core_properties.title = f"{SOFT_NAME} {SOFT_VER} 软件说明书"
    doc.core_properties.author = SOFT_NAME
    OUT.parent.mkdir(parents=True, exist_ok=True)
    doc.save(OUT)
    print("已生成：", OUT)

if __name__ == "__main__":
    build()
