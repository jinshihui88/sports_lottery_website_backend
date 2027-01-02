package com.sports.lottery.util;

import com.sports.lottery.common.AiServiceException;
import com.sports.lottery.config.AiProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * AI 接口 Redis 限流器（固定窗口计数）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AiRateLimiter {

    private static final String KEY_PREFIX = "sports:ai:ratelimit:";

    private final StringRedisTemplate stringRedisTemplate;
    private final AiProperties aiProperties;

    /**
     * 校验当前用户生成复盘报告的频率
     *
     * @param userId 用户ID
     */
    public void checkReviewLimit(Long userId) {
        check("review", userId, "AI 复盘生成",
                aiProperties.getReviewRateLimit(), aiProperties.getReviewRateWindowSeconds());
    }

    /**
     * 校验当前用户发起 AI 对话的频率
     *
     * @param userId 用户ID
     */
    public void checkChatLimit(Long userId) {
        check("chat", userId, "AI 对话",
                aiProperties.getChatRateLimit(), aiProperties.getChatRateWindowSeconds());
    }

    private void check(String action, Long userId, String actionLabel, int limit, int windowSeconds) {
        if (limit <= 0 || windowSeconds <= 0) {
            return;
        }
        String key = KEY_PREFIX + action + ":" + userId;
        try {
            Long count = stringRedisTemplate.opsForValue().increment(key);
            if (count == null) {
                return;
            }
            if (count == 1L) {
                stringRedisTemplate.expire(key, windowSeconds, TimeUnit.SECONDS);
            } else {
                Long ttl = stringRedisTemplate.getExpire(key, TimeUnit.SECONDS);
                if (ttl == null || ttl <= 0) {
                    // 兜底：防止 key 没有过期时间导致永久限流
                    stringRedisTemplate.expire(key, windowSeconds, TimeUnit.SECONDS);
                }
            }
            if (count > limit) {
                Long ttl = stringRedisTemplate.getExpire(key, TimeUnit.SECONDS);
                long waitSeconds = ttl == null || ttl <= 0 ? windowSeconds : ttl;
                throw new AiServiceException(String.format("%s过于频繁：每 %s最多 %d 次，请 %d 秒后再试",
                        actionLabel, windowText(windowSeconds), limit, waitSeconds));
            }
        } catch (AiServiceException e) {
            throw e;
        } catch (Exception e) {
            // Redis 异常时放行，避免限流组件故障阻塞 AI 功能
            log.warn("Redis 限流检查失败，本次放行: action={}, userId={}, error={}", action, userId, e.getMessage());
        }
    }

    private String windowText(int windowSeconds) {
        if (windowSeconds % 3600 == 0) {
            return (windowSeconds / 3600) + " 小时";
        }
        if (windowSeconds % 60 == 0) {
            return (windowSeconds / 60) + " 分钟";
        }
        return windowSeconds + " 秒";
    }
}
