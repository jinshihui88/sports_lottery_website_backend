package com.sports.lottery.util;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.sports.lottery.common.AiServiceException;
import com.sports.lottery.config.AiProperties;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * DeepSeek 对话接口客户端（OpenAI 兼容协议，支持同步与流式）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DeepSeekClient {

    private final AiProperties aiProperties;

    private HttpClient httpClient;

    /**
     * 初始化 HTTP 客户端
     */
    @PostConstruct
    public void init() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(aiProperties.getConnectTimeoutMs()))
                .build();
    }

    /**
     * 调用 DeepSeek Chat Completions 接口（非流式）
     *
     * @param messages 对话消息列表
     * @param maxTokens 最大输出 token 数
     * @param temperature 采样温度
     * @param jsonResponse 是否要求返回 JSON 对象
     * @return DeepSeek 返回结果
     */
    public DeepSeekResult chat(List<ChatMessage> messages, int maxTokens, double temperature, boolean jsonResponse) {
        HttpRequest request = buildRequest(messages, maxTokens, temperature, jsonResponse, false);

        HttpResponse<String> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (HttpTimeoutException e) {
            log.warn("DeepSeek 请求超时: {}", e.getMessage());
            throw new AiServiceException("AI 响应超时，请稍后重试", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AiServiceException("AI 请求被中断，请稍后重试", e);
        } catch (Exception e) {
            log.error("DeepSeek 请求异常: {}", e.getMessage());
            throw new AiServiceException("调用 AI 服务失败，请检查服务器网络后重试", e);
        }

        String responseBody = response.body() == null ? "" : response.body();
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            log.warn("DeepSeek 接口返回异常状态码: {}, body={}", response.statusCode(), abbreviate(responseBody, 300));
            throw new AiServiceException(mapErrorMessage(response.statusCode()));
        }

        try {
            JSONObject root = JSON.parseObject(responseBody);
            JSONArray choices = root == null ? null : root.getJSONArray("choices");
            JSONObject first = choices == null || choices.isEmpty() ? null : choices.getJSONObject(0);
            JSONObject message = first == null ? null : first.getJSONObject("message");
            String content = message == null ? null : message.getString("content");
            if (!StringUtils.hasText(content)) {
                log.warn("DeepSeek 返回内容为空: {}", abbreviate(responseBody, 300));
                throw new AiServiceException("AI 未返回有效内容，请稍后重试");
            }
            JSONObject usage = root.getJSONObject("usage");
            return new DeepSeekResult(
                    content,
                    root.getString("model"),
                    usage == null ? null : usage.getInteger("prompt_tokens"),
                    usage == null ? null : usage.getInteger("completion_tokens"));
        } catch (AiServiceException e) {
            throw e;
        } catch (Exception e) {
            log.error("解析 DeepSeek 响应失败: {}", e.getMessage());
            throw new AiServiceException("解析 AI 返回结果失败，请稍后重试", e);
        }
    }

    /**
     * 调用 DeepSeek Chat Completions 接口（流式 SSE）
     *
     * @param messages 对话消息列表
     * @param maxTokens 最大输出 token 数
     * @param temperature 采样温度
     * @param jsonResponse 是否要求返回 JSON 对象
     * @param onDelta 增量内容回调，每收到一个文本片段调用一次
     * @return 完整输出结果
     */
    public DeepSeekStreamResult streamChat(List<ChatMessage> messages, int maxTokens, double temperature,
                                           boolean jsonResponse, Consumer<String> onDelta) {
        HttpRequest request = buildRequest(messages, maxTokens, temperature, jsonResponse, true);

        HttpResponse<Stream<String>> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofLines());
        } catch (HttpTimeoutException e) {
            log.warn("DeepSeek 流式请求超时: {}", e.getMessage());
            throw new AiServiceException("AI 响应超时，请稍后重试", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AiServiceException("AI 请求被中断，请稍后重试", e);
        } catch (Exception e) {
            log.error("DeepSeek 流式请求异常: {}", e.getMessage());
            throw new AiServiceException("调用 AI 服务失败，请检查服务器网络后重试", e);
        }

        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            String errorBody = "";
            try (Stream<String> lines = response.body()) {
                errorBody = lines.limit(20).collect(Collectors.joining("\n"));
            } catch (Exception ignored) {
                // 忽略读取错误体失败
            }
            log.warn("DeepSeek 流式接口返回异常状态码: {}, body={}", response.statusCode(), abbreviate(errorBody, 300));
            throw new AiServiceException(mapErrorMessage(response.statusCode()));
        }

        StringBuilder content = new StringBuilder();
        String model = null;
        try (Stream<String> lines = response.body()) {
            Iterator<String> iterator = lines.iterator();
            while (iterator.hasNext()) {
                String line = iterator.next();
                if (line == null || !line.startsWith("data:")) {
                    continue;
                }
                String data = line.substring(5).trim();
                if (data.isEmpty()) {
                    continue;
                }
                if ("[DONE]".equals(data)) {
                    break;
                }
                JSONObject chunk = parseChunk(data);
                if (chunk == null) {
                    continue;
                }
                if (StringUtils.hasText(chunk.getString("model"))) {
                    model = chunk.getString("model");
                }
                JSONObject error = chunk.getJSONObject("error");
                if (error != null) {
                    log.warn("DeepSeek 流式返回错误: {}", abbreviate(error.toJSONString(), 300));
                    throw new AiServiceException("AI 服务返回错误，请稍后重试");
                }
                JSONArray choices = chunk.getJSONArray("choices");
                if (choices == null || choices.isEmpty()) {
                    continue;
                }
                JSONObject first = choices.getJSONObject(0);
                JSONObject delta = first == null ? null : first.getJSONObject("delta");
                String piece = delta == null ? null : delta.getString("content");
                if (piece == null || piece.isEmpty()) {
                    continue;
                }
                content.append(piece);
                if (onDelta != null) {
                    onDelta.accept(piece);
                }
            }
        } catch (UncheckedIOException e) {
            log.warn("DeepSeek 流式响应中断: {}", e.getMessage());
            throw new AiServiceException("AI 流式响应中断，请稍后重试", e);
        }

        String fullContent = content.toString();
        if (!StringUtils.hasText(fullContent)) {
            throw new AiServiceException("AI 未返回有效内容，请稍后重试");
        }
        return new DeepSeekStreamResult(fullContent, model);
    }

    /**
     * 拼接 DeepSeek 对话消息列表
     *
     * @param messages 消息列表
     * @return 消息列表副本
     */
    public static List<ChatMessage> buildMessages(ChatMessage... messages) {
        List<ChatMessage> list = new ArrayList<>();
        for (ChatMessage message : messages) {
            if (message != null) {
                list.add(message);
            }
        }
        return list;
    }

    private JSONObject parseChunk(String data) {
        try {
            return JSON.parseObject(data);
        } catch (Exception e) {
            log.warn("忽略无法解析的 DeepSeek 流式数据块: {}", abbreviate(data, 120));
            return null;
        }
    }

    private HttpRequest buildRequest(List<ChatMessage> messages, int maxTokens, double temperature,
                                     boolean jsonResponse, boolean stream) {
        if (!aiProperties.isEnabled()) {
            throw new AiServiceException("AI 功能未启用，请检查配置 lottery.ai.enabled");
        }
        if (!StringUtils.hasText(aiProperties.getApiKey())) {
            throw new AiServiceException("未配置 DeepSeek API Key，请设置环境变量 DEEPSEEK_API_KEY 后重启后端服务");
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", aiProperties.getModel());
        payload.put("messages", messages);
        payload.put("temperature", temperature);
        payload.put("max_tokens", maxTokens);
        payload.put("stream", stream);
        if (jsonResponse) {
            payload.put("response_format", Map.of("type", "json_object"));
        }

        return HttpRequest.newBuilder()
                .uri(URI.create(normalizeBaseUrl(aiProperties.getBaseUrl()) + "/chat/completions"))
                .timeout(Duration.ofMillis(aiProperties.getReadTimeoutMs()))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + aiProperties.getApiKey().trim())
                .POST(HttpRequest.BodyPublishers.ofString(JSON.toJSONString(payload), StandardCharsets.UTF_8))
                .build();
    }

    private String normalizeBaseUrl(String baseUrl) {
        String url = StringUtils.hasText(baseUrl) ? baseUrl.trim() : "https://api.deepseek.com";
        while (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        return url;
    }

    private String mapErrorMessage(int statusCode) {
        return switch (statusCode) {
            case 401, 403 -> "DeepSeek 鉴权失败，请检查环境变量 DEEPSEEK_API_KEY 是否有效";
            case 402 -> "DeepSeek 账户余额不足，请充值后重试";
            case 429 -> "DeepSeek 请求过于频繁，请稍后重试";
            case 500, 502, 503, 504 -> "DeepSeek 服务暂时不可用，请稍后重试";
            default -> "调用 DeepSeek 失败（HTTP " + statusCode + "），请稍后重试";
        };
    }

    private String abbreviate(String text, int maxLength) {
        if (text == null) {
            return "";
        }
        return text.length() <= maxLength ? text : text.substring(0, maxLength) + "...";
    }

    /**
     * DeepSeek 对话消息
     */
    public static class ChatMessage {

        /** 角色：system / user / assistant */
        private final String role;

        /** 消息内容 */
        private final String content;

        public ChatMessage(String role, String content) {
            this.role = role;
            this.content = content;
        }

        public String getRole() {
            return role;
        }

        public String getContent() {
            return content;
        }
    }

    /**
     * DeepSeek 非流式调用结果
     *
     * @param content 模型输出内容
     * @param model 实际使用的模型
     * @param promptTokens 输入 token 数
     * @param completionTokens 输出 token 数
     */
    public record DeepSeekResult(String content, String model, Integer promptTokens, Integer completionTokens) {
    }

    /**
     * DeepSeek 流式调用结果
     *
     * @param content 完整输出内容
     * @param model 实际使用的模型
     */
    public record DeepSeekStreamResult(String content, String model) {
    }
}
