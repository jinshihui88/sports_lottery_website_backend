package com.sports.lottery.service.impl;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.sports.lottery.common.AiServiceException;
import com.sports.lottery.common.AiStreamAbortedException;
import com.sports.lottery.config.AiProperties;
import com.sports.lottery.dto.AiChatMessageVO;
import com.sports.lottery.dto.AiChatResponse;
import com.sports.lottery.dto.AiCoachChatRequest;
import com.sports.lottery.dto.AiReviewContent;
import com.sports.lottery.dto.AiReviewDetailResponse;
import com.sports.lottery.dto.AiReviewGenerateRequest;
import com.sports.lottery.dto.AiReviewPageItem;
import com.sports.lottery.entity.AiChatMessage;
import com.sports.lottery.entity.AiReview;
import com.sports.lottery.mapper.AiChatMessageMapper;
import com.sports.lottery.mapper.AiReviewMapper;
import com.sports.lottery.service.AiReviewService;
import com.sports.lottery.util.AiRateLimiter;
import com.sports.lottery.util.DeepSeekClient;
import com.sports.lottery.util.DeepSeekClient.ChatMessage;
import com.sports.lottery.util.DeepSeekClient.DeepSeekResult;
import com.sports.lottery.util.DeepSeekClient.DeepSeekStreamResult;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * AI 复盘教练服务实现类
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiReviewServiceImpl extends ServiceImpl<AiReviewMapper, AiReview> implements AiReviewService {

    private static final String RANGE_7D = "7d";
    private static final String RANGE_30D = "30d";
    private static final String RANGE_90D = "90d";
    private static final String RANGE_ALL = "all";
    private static final String RANGE_CUSTOM = "custom";

    /** SSE 流超时时间（毫秒），需大于模型读取超时 */
    private static final long STREAM_TIMEOUT_MS = 150_000L;

    private static final String REVIEW_SYSTEM_PROMPT = """
            你是一名严谨、克制的投注纪律复盘教练，服务于个人投注记录管理系统。你的职责是帮助用户从自己的历史投注数据中发现纪律、资金管理与决策习惯上的问题，而不是预测比赛或推荐投注。

            必须遵守的规则：
            1. 只能使用用户消息中提供的「数据快照（JSON）」里的事实与数字，严禁编造任何未提供的数字、比赛、人物或结论；快照中没有的信息要明确说明“数据中没有”。
            2. 严禁预测任何比赛结果、比分或赔率走势；严禁推荐具体投注选项、球队或玩法；严禁出现“稳赚、回本、翻倍、加注追损”等话术；不得鼓励增加投注金额。
            3. 金额单位均为人民币元。引用数字必须与快照一致，不要自行换算或改写口径。
            4. 注意口径差异：summary、leagueStats、betTypeStats、oddsProfile、dailyStats、recentRecords 属于用户所选统计区间；discipline（纪律评分与理由/信心分组）、recommendation（跟单归因）为全周期口径；risk（资金守卫指标）为当前时点口径。引用时要说明是哪一类口径。
            5. 如果某些数据缺失（例如 dataCompleteness 显示复盘字段填写数为 0、样本量过小），必须直接指出这个局限，并给出如何补数据的建议，不要假装知道用户为什么出手。
            6. 建议必须具体、可执行、可被后续数据验证，并按对亏损或风险的影响程度排序；不要空泛说教。
            7. 语气客观、直接、克制，不夸张、不迎合。
            8. 只输出一个 JSON 对象，不要输出 Markdown 代码块标记或任何解释文字。

            输出 JSON 结构（字段名必须一致）：
            {
              "headline": "一句话结论，40 字以内",
              "highlights": ["做得好的地方，1 至 3 条，每条引用快照中的具体数字"],
              "problems": [
                {"title": "问题标题，15 字以内", "evidence": "快照中的数据依据，引用具体数字", "suggestion": "对应的改进建议"}
              ],
              "actions": ["接下来最优先执行的具体动作，2 至 4 条，尽量带可量化的标准"],
              "riskWarning": "结合资金守卫规则的风险提示，或需要守住的边界"
            }
            """;

    private static final String CHAT_SYSTEM_PROMPT = """
            你是投注记录管理系统的 AI 复盘教练，正在与用户对话。你只能基于下方提供的「数据快照」与「复盘报告」回答用户问题。

            必须遵守的规则：
            1. 只引用数据快照或复盘报告中存在的事实与数字；没有提到的信息就回答“数据中没有”，禁止编造。
            2. 不预测任何比赛结果、比分或赔率走势；不推荐具体投注选项、球队或玩法；不承诺收益；不鼓励追损或加大投注金额。
            3. 如果用户要求预测比赛或索要投注推荐，礼貌拒绝，并说明你只能做复盘、纪律与资金管理分析。
            4. 用纯文本回答，不使用 Markdown 标记（不要出现 **、#、``` 等符号），可用分段和短横线列表；先给结论再给依据，必要时使用短列表；金额单位为人民币元。
            5. 注意口径：summary、leagueStats、betTypeStats、oddsProfile、dailyStats、recentRecords 属于所选区间；discipline、recommendation 为全周期口径；risk 为当前时点口径。
            6. 如果数据不足（例如复盘字段填写率为 0、样本量过小），要明确说明数据局限，不要臆测用户心理。
            """;

    private final AiSnapshotBuilder snapshotBuilder;
    private final DeepSeekClient deepSeekClient;
    private final AiProperties aiProperties;
    private final AiRateLimiter aiRateLimiter;
    private final AiChatMessageMapper aiChatMessageMapper;

    /** AI 流式任务线程池 */
    private final ExecutorService streamExecutor = Executors.newFixedThreadPool(4, runnable -> {
        Thread thread = new Thread(runnable, "ai-stream");
        thread.setDaemon(true);
        return thread;
    });

    /**
     * 应用关闭时释放流式任务线程池
     */
    @PreDestroy
    public void shutdownStreamExecutor() {
        streamExecutor.shutdownNow();
    }

    @Override
    public AiReviewDetailResponse generateReview(Long userId, AiReviewGenerateRequest request) {
        aiRateLimiter.checkReviewLimit(userId);
        AiReviewGenerateRequest req = request == null ? new AiReviewGenerateRequest() : request;
        Period period = resolvePeriod(req.getRange(), req.getStartDate(), req.getEndDate());

        Map<String, Object> snapshot = snapshotBuilder.build(userId, period.start(), period.end(), period.label());
        if (extractTotalBets(snapshot) <= 0) {
            throw new AiServiceException("所选区间内没有投注记录，无法生成复盘");
        }
        String snapshotJson = JSON.toJSONString(snapshot);

        DeepSeekResult result = deepSeekClient.chat(
                buildReviewMessages(period, snapshotJson), aiProperties.getReviewMaxTokens(), 0.3, true);
        String model = StringUtils.hasText(result.model()) ? result.model() : aiProperties.getModel();
        AiReview entity = saveReview(userId, period, snapshotJson, result.content(), model,
                result.promptTokens(), result.completionTokens());
        return toDetail(entity);
    }

    @Override
    public SseEmitter streamReview(Long userId, AiReviewGenerateRequest request) {
        SseEmitter emitter = new SseEmitter(STREAM_TIMEOUT_MS);
        streamExecutor.execute(() -> {
            try {
                AiReviewGenerateRequest req = request == null ? new AiReviewGenerateRequest() : request;
                aiRateLimiter.checkReviewLimit(userId);
                Period period = resolvePeriod(req.getRange(), req.getStartDate(), req.getEndDate());

                sendEvent(emitter, "stage", Map.of("message", "正在汇总「" + period.label() + "」的投注数据快照..."));
                Map<String, Object> snapshot = snapshotBuilder.build(userId, period.start(), period.end(), period.label());
                if (extractTotalBets(snapshot) <= 0) {
                    throw new AiServiceException("所选区间内没有投注记录，无法生成复盘");
                }
                String snapshotJson = JSON.toJSONString(snapshot);

                sendEvent(emitter, "stage", Map.of("message", "数据已就绪，DeepSeek 正在撰写复盘报告..."));
                DeepSeekStreamResult result = deepSeekClient.streamChat(
                        buildReviewMessages(period, snapshotJson), aiProperties.getReviewMaxTokens(), 0.3, true,
                        chunk -> sendEvent(emitter, "delta", Map.of("content", chunk)));

                String model = StringUtils.hasText(result.model()) ? result.model() : aiProperties.getModel();
                AiReview entity = saveReview(userId, period, snapshotJson, result.content(), model, null, null);
                sendEvent(emitter, "done", toDetail(entity));
                safeComplete(emitter);
            } catch (AiServiceException e) {
                sendErrorAndComplete(emitter, e.getMessage());
            } catch (AiStreamAbortedException e) {
                log.info("客户端断开，终止 AI 复盘流式输出: {}", e.getMessage());
                safeComplete(emitter);
            } catch (Exception e) {
                log.error("流式生成 AI 复盘报告失败, userId={}", userId, e);
                sendErrorAndComplete(emitter, "生成 AI 复盘报告失败，请稍后重试");
            }
        });
        return emitter;
    }

    @Override
    public IPage<AiReviewPageItem> getReviewPage(Long userId, int current, int size) {
        int pageNum = Math.max(1, current);
        int pageSize = Math.min(20, Math.max(1, size));
        Page<AiReview> page = page(new Page<>(pageNum, pageSize), new LambdaQueryWrapper<AiReview>()
                .eq(AiReview::getUserId, userId)
                .orderByDesc(AiReview::getCreateTime)
                .orderByDesc(AiReview::getId));
        return page.convert(this::toPageItem);
    }

    @Override
    public AiReviewDetailResponse getReviewDetail(Long userId, Long id) {
        AiReview review = getOwnedReview(userId, id);
        return toDetail(review);
    }

    @Override
    public boolean deleteReview(Long userId, Long id) {
        AiReview review = getOwnedReview(userId, id);
        aiChatMessageMapper.delete(new LambdaQueryWrapper<AiChatMessage>()
                .eq(AiChatMessage::getUserId, userId)
                .eq(AiChatMessage::getReviewId, review.getId()));
        return removeById(review.getId());
    }

    @Override
    public AiChatResponse chat(Long userId, AiCoachChatRequest request) {
        String question = validateQuestion(request);
        aiRateLimiter.checkChatLimit(userId);
        ChatSession session = prepareChatSession(userId, question,
                request.getReviewId(), request.getRange(), request.getStartDate(), request.getEndDate());
        boolean answered = false;
        try {
            DeepSeekResult result = deepSeekClient.chat(
                    session.messages(), aiProperties.getChatMaxTokens(), 0.5, false);
            String answer = result.content().trim();
            String model = StringUtils.hasText(result.model()) ? result.model() : aiProperties.getModel();
            saveChatMessage(userId, session.reviewId(), "assistant", answer, model);
            answered = true;
            return new AiChatResponse(session.reviewId(), answer, model);
        } catch (RuntimeException e) {
            if (!answered) {
                rollbackUserMessage(session);
            }
            throw e;
        }
    }

    @Override
    public SseEmitter streamChat(Long userId, AiCoachChatRequest request) {
        SseEmitter emitter = new SseEmitter(STREAM_TIMEOUT_MS);
        streamExecutor.execute(() -> {
            ChatSession session = null;
            boolean answered = false;
            try {
                String question = validateQuestion(request);
                aiRateLimiter.checkChatLimit(userId);
                session = prepareChatSession(userId, question,
                        request.getReviewId(), request.getRange(), request.getStartDate(), request.getEndDate());

                sendEvent(emitter, "stage", Map.of("message", "AI 正在思考..."));
                DeepSeekStreamResult result = deepSeekClient.streamChat(
                        session.messages(), aiProperties.getChatMaxTokens(), 0.5, false,
                        chunk -> sendEvent(emitter, "delta", Map.of("content", chunk)));

                String answer = result.content().trim();
                String model = StringUtils.hasText(result.model()) ? result.model() : aiProperties.getModel();
                saveChatMessage(userId, session.reviewId(), "assistant", answer, model);
                answered = true;
                sendEvent(emitter, "done", new AiChatResponse(session.reviewId(), answer, model));
                safeComplete(emitter);
            } catch (AiServiceException e) {
                if (!answered) {
                    rollbackUserMessage(session);
                }
                sendErrorAndComplete(emitter, e.getMessage());
            } catch (AiStreamAbortedException e) {
                log.info("客户端断开，终止 AI 对话流式输出: {}", e.getMessage());
                if (!answered) {
                    rollbackUserMessage(session);
                }
                safeComplete(emitter);
            } catch (Exception e) {
                log.error("流式 AI 对话失败, userId={}", userId, e);
                if (!answered) {
                    rollbackUserMessage(session);
                }
                sendErrorAndComplete(emitter, "AI 回答失败，请稍后重试");
            }
        });
        return emitter;
    }

    @Override
    public List<AiChatMessageVO> getChatHistory(Long userId, Long reviewId, Integer limit) {
        int size = limit == null ? 50 : Math.min(100, Math.max(1, limit));
        if (reviewId != null) {
            getOwnedReview(userId, reviewId);
        }
        LambdaQueryWrapper<AiChatMessage> wrapper = new LambdaQueryWrapper<AiChatMessage>()
                .eq(AiChatMessage::getUserId, userId);
        if (reviewId != null) {
            wrapper.eq(AiChatMessage::getReviewId, reviewId);
        } else {
            wrapper.isNull(AiChatMessage::getReviewId);
        }
        wrapper.orderByDesc(AiChatMessage::getId).last("LIMIT " + size);
        List<AiChatMessage> list = new ArrayList<>(aiChatMessageMapper.selectList(wrapper));
        Collections.reverse(list);

        List<AiChatMessageVO> result = new ArrayList<>();
        for (AiChatMessage message : list) {
            AiChatMessageVO vo = new AiChatMessageVO();
            vo.setId(message.getId());
            vo.setRole(message.getRole());
            vo.setContent(message.getContent());
            vo.setModel(message.getModel());
            vo.setCreateTime(message.getCreateTime());
            result.add(vo);
        }
        return result;
    }

    private String validateQuestion(AiCoachChatRequest request) {
        if (request == null || !StringUtils.hasText(request.getQuestion())) {
            throw new AiServiceException("问题不能为空");
        }
        String question = request.getQuestion().trim();
        if (question.length() > 500) {
            throw new AiServiceException("问题长度不能超过 500 字");
        }
        return question;
    }

    /**
     * 准备对话上下文：校验报告归属/构建快照、读取历史对话、保存本轮用户消息
     */
    private ChatSession prepareChatSession(Long userId, String question, Long reviewId,
                                           String range, String startDate, String endDate) {
        String snapshotJson;
        String contentJson = null;
        if (reviewId != null) {
            AiReview review = getOwnedReview(userId, reviewId);
            snapshotJson = review.getSnapshotJson();
            contentJson = review.getContentJson();
            if (!StringUtils.hasText(snapshotJson)) {
                throw new AiServiceException("该复盘报告缺少数据快照，请重新生成后再追问");
            }
        } else {
            Period period = resolvePeriod(range, startDate, endDate);
            Map<String, Object> snapshot = snapshotBuilder.build(userId, period.start(), period.end(), period.label());
            if (extractTotalBets(snapshot) <= 0) {
                throw new AiServiceException("所选区间内没有投注记录，无法回答");
            }
            snapshotJson = JSON.toJSONString(snapshot);
        }

        List<AiChatMessage> priorMessages = loadRecentChatMessages(userId, reviewId, aiProperties.getChatHistoryLimit());

        StringBuilder systemPrompt = new StringBuilder(CHAT_SYSTEM_PROMPT);
        systemPrompt.append("\n\n【数据快照（JSON）】\n").append(snapshotJson);
        if (StringUtils.hasText(contentJson)) {
            systemPrompt.append("\n\n【本次复盘报告（JSON）】\n").append(contentJson);
        }

        List<ChatMessage> messages = new ArrayList<>();
        messages.add(new ChatMessage("system", systemPrompt.toString()));
        for (AiChatMessage item : priorMessages) {
            if (!StringUtils.hasText(item.getContent()) || !StringUtils.hasText(item.getRole())) {
                continue;
            }
            if (!"user".equals(item.getRole()) && !"assistant".equals(item.getRole())) {
                continue;
            }
            String content = item.getContent().trim();
            if (content.length() > 1200) {
                content = content.substring(0, 1200);
            }
            messages.add(new ChatMessage(item.getRole(), content));
        }
        messages.add(new ChatMessage("user", question));

        AiChatMessage userMessage = saveChatMessage(userId, reviewId, "user", question, null);
        return new ChatSession(reviewId, userMessage.getId(), messages);
    }

    /**
     * 读取指定报告（或未绑定报告）最近的对话消息，按时间正序返回
     */
    private List<AiChatMessage> loadRecentChatMessages(Long userId, Long reviewId, int limit) {
        if (limit <= 0) {
            return new ArrayList<>();
        }
        LambdaQueryWrapper<AiChatMessage> wrapper = new LambdaQueryWrapper<AiChatMessage>()
                .eq(AiChatMessage::getUserId, userId);
        if (reviewId != null) {
            wrapper.eq(AiChatMessage::getReviewId, reviewId);
        } else {
            wrapper.isNull(AiChatMessage::getReviewId);
        }
        wrapper.orderByDesc(AiChatMessage::getId).last("LIMIT " + limit);
        List<AiChatMessage> list = new ArrayList<>(aiChatMessageMapper.selectList(wrapper));
        Collections.reverse(list);
        return list;
    }

    private AiChatMessage saveChatMessage(Long userId, Long reviewId, String role, String content, String model) {
        AiChatMessage message = new AiChatMessage();
        message.setUserId(userId);
        message.setReviewId(reviewId);
        message.setRole(role);
        message.setContent(content);
        message.setModel(model);
        message.setDeleted(0);
        aiChatMessageMapper.insert(message);
        return message;
    }

    /**
     * 对话失败时回滚本轮用户消息，避免历史中留下未回答的孤立提问
     */
    private void rollbackUserMessage(ChatSession session) {
        if (session == null || session.userMessageId() == null) {
            return;
        }
        try {
            aiChatMessageMapper.deleteById(session.userMessageId());
        } catch (Exception e) {
            log.warn("回滚 AI 对话用户消息失败, messageId={}: {}", session.userMessageId(), e.getMessage());
        }
    }

    private List<ChatMessage> buildReviewMessages(Period period, String snapshotJson) {
        String userPrompt = "请基于以下数据快照，为用户生成一份投注复盘报告。\n统计区间："
                + period.label() + describePeriod(period)
                + "\n数据快照（JSON）：\n" + snapshotJson;
        List<ChatMessage> messages = new ArrayList<>();
        messages.add(new ChatMessage("system", REVIEW_SYSTEM_PROMPT));
        messages.add(new ChatMessage("user", userPrompt));
        return messages;
    }

    private AiReview saveReview(Long userId, Period period, String snapshotJson, String rawContent,
                                String model, Integer promptTokens, Integer completionTokens) {
        AiReviewContent content = parseReviewContent(rawContent);
        boolean structured = content != null;

        AiReview entity = new AiReview();
        entity.setUserId(userId);
        entity.setRangeCode(period.code());
        entity.setPeriodStart(period.start());
        entity.setPeriodEnd(period.end());
        entity.setHeadline(structured ? content.getHeadline() : "AI 复盘报告");
        entity.setSnapshotJson(snapshotJson);
        entity.setContentJson(structured ? JSON.toJSONString(content) : null);
        entity.setRawContent(rawContent);
        entity.setStructured(structured ? 1 : 0);
        entity.setModel(model);
        entity.setPromptTokens(promptTokens);
        entity.setCompletionTokens(completionTokens);
        entity.setDeleted(0);
        save(entity);
        if (entity.getCreateTime() != null) {
            // 去掉纳秒，避免流式 done 事件中的时间串前端解析失败
            entity.setCreateTime(entity.getCreateTime().withNano(0));
        }
        return entity;
    }

    private AiReview getOwnedReview(Long userId, Long id) {
        if (id == null) {
            throw new AiServiceException("复盘报告不存在");
        }
        AiReview review = getById(id);
        if (review == null || !userId.equals(review.getUserId())) {
            throw new AiServiceException("复盘报告不存在");
        }
        return review;
    }

    private void sendEvent(SseEmitter emitter, String eventName, Object data) {
        try {
            emitter.send(SseEmitter.event().name(eventName).data(JSON.toJSONString(data)));
        } catch (Exception e) {
            throw new AiStreamAbortedException("SSE 发送失败：" + e.getMessage(), e);
        }
    }

    private void sendErrorAndComplete(SseEmitter emitter, String message) {
        try {
            sendEvent(emitter, "error",
                    Map.of("message", StringUtils.hasText(message) ? message : "AI 服务异常，请稍后重试"));
        } catch (AiStreamAbortedException ignored) {
            // 客户端已断开，无需再发送错误事件
        } finally {
            safeComplete(emitter);
        }
    }

    private void safeComplete(SseEmitter emitter) {
        try {
            emitter.complete();
        } catch (Exception ignored) {
            // 已完成或客户端已断开
        }
    }

    private AiReviewDetailResponse toDetail(AiReview entity) {
        AiReviewDetailResponse response = new AiReviewDetailResponse();
        response.setId(entity.getId());
        response.setRangeCode(entity.getRangeCode());
        response.setRangeLabel(rangeLabel(entity.getRangeCode(), entity.getPeriodStart(), entity.getPeriodEnd()));
        response.setPeriodStart(entity.getPeriodStart());
        response.setPeriodEnd(entity.getPeriodEnd());
        response.setHeadline(entity.getHeadline());
        response.setModel(entity.getModel());
        response.setCreateTime(entity.getCreateTime());
        response.setStructured(entity.getStructured() == null || entity.getStructured() == 1);
        response.setRawContent(entity.getRawContent());

        if (StringUtils.hasText(entity.getContentJson())) {
            try {
                AiReviewContent content = JSON.parseObject(entity.getContentJson(), AiReviewContent.class);
                if (content != null) {
                    normalizeContent(content);
                    response.setHeadline(content.getHeadline());
                    response.setHighlights(content.getHighlights());
                    response.setProblems(content.getProblems());
                    response.setActions(content.getActions());
                    response.setRiskWarning(content.getRiskWarning());
                }
            } catch (Exception e) {
                log.warn("解析已存储的复盘内容失败，reviewId={}: {}", entity.getId(), e.getMessage());
                response.setStructured(false);
            }
        }

        fillSummary(response, entity.getSnapshotJson());
        return response;
    }

    private AiReviewPageItem toPageItem(AiReview entity) {
        AiReviewPageItem item = new AiReviewPageItem();
        item.setId(entity.getId());
        item.setRangeCode(entity.getRangeCode());
        item.setRangeLabel(rangeLabel(entity.getRangeCode(), entity.getPeriodStart(), entity.getPeriodEnd()));
        item.setPeriodStart(entity.getPeriodStart());
        item.setPeriodEnd(entity.getPeriodEnd());
        item.setHeadline(entity.getHeadline());
        item.setCreateTime(entity.getCreateTime());
        if (StringUtils.hasText(entity.getSnapshotJson())) {
            try {
                JSONObject snapshot = JSON.parseObject(entity.getSnapshotJson());
                JSONObject summary = snapshot == null ? null : snapshot.getJSONObject("summary");
                if (summary != null) {
                    item.setTotalBets(summary.getInteger("totalBets"));
                    item.setNetProfit(summary.getBigDecimal("netProfit"));
                }
            } catch (Exception e) {
                log.warn("解析复盘快照摘要失败，reviewId={}: {}", entity.getId(), e.getMessage());
            }
        }
        return item;
    }

    private void fillSummary(AiReviewDetailResponse response, String snapshotJson) {
        if (!StringUtils.hasText(snapshotJson)) {
            return;
        }
        try {
            JSONObject snapshot = JSON.parseObject(snapshotJson);
            JSONObject summary = snapshot == null ? null : snapshot.getJSONObject("summary");
            if (summary == null) {
                return;
            }
            response.setTotalBets(summary.getInteger("totalBets"));
            BigDecimal totalAmount = summary.getBigDecimal("totalAmount");
            BigDecimal netProfit = summary.getBigDecimal("netProfit");
            response.setTotalAmount(totalAmount == null ? BigDecimal.ZERO : totalAmount);
            response.setNetProfit(netProfit == null ? BigDecimal.ZERO : netProfit);
            Double winRate = summary.getDouble("winRate");
            response.setWinRate(winRate == null ? 0.0 : winRate);
        } catch (Exception e) {
            log.warn("解析复盘快照摘要失败: {}", e.getMessage());
        }
    }

    private AiReviewContent parseReviewContent(String rawContent) {
        String text = stripCodeFence(rawContent);
        if (!StringUtils.hasText(text)) {
            return null;
        }
        try {
            AiReviewContent content = JSON.parseObject(text, AiReviewContent.class);
            if (content == null || !StringUtils.hasText(content.getHeadline())) {
                log.warn("AI 复盘内容缺少 headline，按非结构化处理");
                return null;
            }
            normalizeContent(content);
            return content;
        } catch (Exception e) {
            log.warn("解析 AI 复盘内容失败，回退为原始文本展示: {}", e.getMessage());
            return null;
        }
    }

    private String stripCodeFence(String rawContent) {
        if (rawContent == null) {
            return "";
        }
        String text = rawContent.trim();
        if (text.startsWith("```")) {
            int firstLineEnd = text.indexOf('\n');
            if (firstLineEnd > 0) {
                text = text.substring(firstLineEnd + 1);
            }
            if (text.endsWith("```")) {
                text = text.substring(0, text.length() - 3);
            }
            text = text.trim();
        }
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start >= 0 && end > start) {
            text = text.substring(start, end + 1);
        }
        return text;
    }

    private void normalizeContent(AiReviewContent content) {
        content.setHeadline(content.getHeadline() == null ? "" : content.getHeadline().trim());
        content.setHighlights(cleanStringList(content.getHighlights()));
        content.setActions(cleanStringList(content.getActions()));
        content.setRiskWarning(content.getRiskWarning() == null ? "" : content.getRiskWarning().trim());
        List<AiReviewContent.Problem> problems = content.getProblems() == null
                ? new ArrayList<>() : content.getProblems();
        problems.removeIf(Objects::isNull);
        for (AiReviewContent.Problem problem : problems) {
            problem.setTitle(StringUtils.hasText(problem.getTitle()) ? problem.getTitle().trim() : "待改进问题");
            problem.setEvidence(problem.getEvidence() == null ? "" : problem.getEvidence().trim());
            problem.setSuggestion(problem.getSuggestion() == null ? "" : problem.getSuggestion().trim());
        }
        content.setProblems(problems);
    }

    private List<String> cleanStringList(List<String> list) {
        if (list == null) {
            return new ArrayList<>();
        }
        return list.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(StringUtils::hasText)
                .toList();
    }

    private int extractTotalBets(Map<String, Object> snapshot) {
        Object summaryObj = snapshot == null ? null : snapshot.get("summary");
        if (!(summaryObj instanceof Map<?, ?> summary)) {
            return 0;
        }
        Object total = summary.get("totalBets");
        if (total instanceof Number number) {
            return number.intValue();
        }
        return 0;
    }

    private String describePeriod(Period period) {
        if (period.start() == null && period.end() == null) {
            return "";
        }
        String start = period.start() == null ? "最早" : period.start().toString();
        String end = period.end() == null ? "最新" : period.end().toString();
        return "（" + start + " ~ " + end + "）";
    }

    private Period resolvePeriod(String range, String startDate, String endDate) {
        String code = StringUtils.hasText(range) ? range.trim().toLowerCase(Locale.ROOT) : RANGE_ALL;
        LocalDate today = LocalDate.now();
        return switch (code) {
            case RANGE_7D -> new Period(RANGE_7D, "近 7 天", today.minusDays(6), today);
            case RANGE_30D -> new Period(RANGE_30D, "近 30 天", today.minusDays(29), today);
            case RANGE_90D -> new Period(RANGE_90D, "近 90 天", today.minusDays(89), today);
            case RANGE_ALL -> new Period(RANGE_ALL, "全部时间", null, null);
            case RANGE_CUSTOM -> {
                if (!StringUtils.hasText(startDate) || !StringUtils.hasText(endDate)) {
                    throw new AiServiceException("自定义区间需要同时选择开始日期和结束日期");
                }
                LocalDate start;
                LocalDate end;
                try {
                    start = LocalDate.parse(startDate.trim());
                    end = LocalDate.parse(endDate.trim());
                } catch (Exception e) {
                    throw new AiServiceException("日期格式应为 yyyy-MM-dd");
                }
                if (start.isAfter(end)) {
                    throw new AiServiceException("开始日期不能晚于结束日期");
                }
                yield new Period(RANGE_CUSTOM, start + " ~ " + end, start, end);
            }
            default -> throw new AiServiceException("不支持的统计区间：" + range);
        };
    }

    private String rangeLabel(String rangeCode, LocalDate start, LocalDate end) {
        if (rangeCode == null) {
            return "全部时间";
        }
        return switch (rangeCode) {
            case RANGE_7D -> "近 7 天";
            case RANGE_30D -> "近 30 天";
            case RANGE_90D -> "近 90 天";
            case RANGE_CUSTOM -> (start == null ? "" : start.toString()) + " ~ " + (end == null ? "" : end.toString());
            default -> "全部时间";
        };
    }

    /**
     * 解析后的统计区间
     *
     * @param code 区间编码
     * @param label 区间展示名称
     * @param start 开始日期（可为空）
     * @param end 结束日期（可为空）
     */
    private record Period(String code, String label, LocalDate start, LocalDate end) {
    }

    /**
     * 对话上下文
     *
     * @param reviewId 关联的复盘报告ID（可为空）
     * @param userMessageId 本轮已保存的用户消息ID
     * @param messages 发送给模型的完整消息列表
     */
    private record ChatSession(Long reviewId, Long userMessageId, List<ChatMessage> messages) {
    }
}
