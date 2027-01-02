package com.sports.lottery.common;

/**
 * AI 服务异常，用于向调用方传递可直接展示的错误信息
 */
public class AiServiceException extends RuntimeException {

    public AiServiceException(String message) {
        super(message);
    }

    public AiServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}
