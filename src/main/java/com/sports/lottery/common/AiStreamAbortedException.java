package com.sports.lottery.common;

/**
 * AI 流式输出中止异常：客户端断开或 SSE 发送失败时抛出，用于提前结束模型流读取
 */
public class AiStreamAbortedException extends RuntimeException {

    public AiStreamAbortedException(String message, Throwable cause) {
        super(message, cause);
    }
}
