# 项目长期记忆

## 仓库位置（2027-01-02 用户明确告知）

- 后端仓库：`D:/project/sports_lottery_website_backend`（当前工作区，Spring Boot + MySQL + Redis，体彩投注记录系统后端）
- 前端仓库：`D:/project/sports_lottery_website_frontend`（Vue 3 + TypeScript + Vite 5 + Element Plus + Pinia + ECharts + FullCalendar，注意根目录 `next.config.js` 是历史遗留，实际是 Vite 项目）
- 以后涉及前端页面/交互的改动去 frontend 仓库；涉及接口/业务/数据的改动去 backend 仓库；跨端需求两边分别修改并保持接口契约一致。

## 技术事实（2027-01-02 核实，README 已过时）

- 后端实际：Spring Boot 4.0.9 / Java 17 / MyBatis-Plus 3.5.17（mybatis-plus-spring-boot4-starter）/ MySQL 8 / Redis / Spring Security + JWT / springdoc 3.0.3。README 写的 2.7.18 不可信。
- 数据表：user、betting_record（含 reason_type/confidence/is_planned/risk_override/home_score/away_score/sport_type）、recommend_record、user_setting（资金守卫规则）、sys_dict_type、sys_dict_data。
- 现有"洞察/评分/告警"均为后端规则模板生成，尚无任何 AI/LLM 代码。
- 前端页面：仪表板、推荐记录、投注记录、一键结算、数据统计、盈亏日历（年度海报）、纪律复盘、赔率画像、跟单归因、个人资料。

## AI 复盘教练（2027-01-02 已实现，DeepSeek）

- 后端新增：`AiCoachController`（/api/ai/reviews 生成/分页/详情/删除、/api/ai/chat 追问）、`AiReviewService`、`AiSnapshotBuilder`（聚合区间统计+纪律+风险+赔率区间+跟单归因+最近明细）、`DeepSeekClient`（JDK HttpClient + fastjson2，勿用 Jackson 因 Boot 4 可能为 Jackson 3）、`AiReview` 实体（表 `ai_review`，已在远程库建表，DDL 在 `sql/ai_review.sql` 与 schema.sql）。
- 流式/持久化/限流（2027-01-02 追加）：`DeepSeekClient.streamChat` 读取 SSE；新增 `POST /api/ai/reviews/stream`、`POST /api/ai/chat/stream`（SseEmitter，事件 stage/delta/done/error，线程池 ai-stream）、`GET /api/ai/chat/history`；对话落库表 `ai_chat_message`（`AiChatMessage`/`AiChatMessageMapper`，随报告删除级联逻辑删除，LLM 历史改为服务端读库，失败回滚用户消息）；`AiRateLimiter` 用 StringRedisTemplate 固定窗口计数（key 前缀 `sports:ai:ratelimit:`，review 10 次/3600s、chat 20 次/60s，Redis 异常放行）；`SecurityConfig` 已加 `.dispatcherTypeMatchers(DispatcherType.ASYNC).permitAll()`，否则 SSE 异步完成会被拦。
- 前端 SSE 用 `fetch` + `ReadableStream`（`utils/ai.ts` 的 `postSseStream`，因 EventSource 不能带 Authorization 与 POST body）；对话历史选中报告时由 `/ai/chat/history` 加载；生成复盘展示 stage + 已接收字数进度。
- 配置：`lottery.ai.*` 在 application-dev/pro.yml，`api-key: ${DEEPSEEK_API_KEY:}`（严禁硬编码）；模型 deepseek-chat（实测返回 model=deepseek-flash）。超时设置：axios 120s，后端 read-timeout 90s。
- 防幻觉：指标全部后端算好做快照，LLM 只解释；复盘要求 JSON schema（headline/highlights/problems/actions/riskWarning），解析失败回退 rawContent；对话要求纯文本禁 Markdown。
- 前端新增：`src/utils/ai.ts`、`src/views/AiCoach.vue`、路由 `/ai-coach`、Layout 菜单"AI 复盘教练"。
- **环境坑**：前端 `.env.development` 写死 `VITE_API_BASE_URL=http://localhost:49152/api`，会绕过 vite proxy 直连 49152 后端；本地验证新后端时需用相对路径 `/api` 或重启 49152 上的进程。前端 dev 端口 80，后端 dev 端口 49152。

## 约定

- 两个仓库均有 AGENTS.md，修改前先读真实代码路径、保持小范围 diff、不动无关文件与已有未提交改动。
- 后端修改规范：Controller 仅做接参/校验/响应封装，业务逻辑放 Service；Controller/Service/Mapper 接口方法与 Entity/DTO/VO 属性补 Javadoc 注释。
