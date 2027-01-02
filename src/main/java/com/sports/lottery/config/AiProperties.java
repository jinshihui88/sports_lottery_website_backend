package com.sports.lottery.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * AI 复盘教练（DeepSeek）配置
 */
@Data
@Component
@ConfigurationProperties(prefix = "lottery.ai")
public class AiProperties {

    /** 是否启用 AI 功能 */
    private boolean enabled = true;

    /** DeepSeek 开放平台接口地址 */
    private String baseUrl = "https://api.deepseek.com";

    /** 使用的模型名称 */
    private String model = "deepseek-chat";

    /** API Key，由环境变量 DEEPSEEK_API_KEY 注入，禁止写死在配置文件 */
    private String apiKey;

    /** 连接超时（毫秒） */
    private int connectTimeoutMs = 10000;

    /** 读取超时（毫秒） */
    private int readTimeoutMs = 90000;

    /** 复盘报告最大输出 token 数 */
    private int reviewMaxTokens = 2000;

    /** 对话回答最大输出 token 数 */
    private int chatMaxTokens = 900;

    /** 对话历史最多携带的消息条数 */
    private int chatHistoryLimit = 6;

    /** 数据快照中最多包含的投注明细条数 */
    private int maxSnapshotRecords = 30;

    /** Redis 限流：单个用户在一个窗口内最多生成复盘报告的次数 */
    private int reviewRateLimit = 10;

    /** Redis 限流：复盘生成限流窗口（秒） */
    private int reviewRateWindowSeconds = 3600;

    /** Redis 限流：单个用户在一个窗口内最多发起对话的次数 */
    private int chatRateLimit = 20;

    /** Redis 限流：对话限流窗口（秒） */
    private int chatRateWindowSeconds = 60;
}
