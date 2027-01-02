package com.sports.lottery.util;

import com.sports.lottery.common.AiServiceException;
import com.sports.lottery.config.AiProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AiRateLimiterTest {

    @Mock
    private StringRedisTemplate stringRedisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private AiProperties aiProperties;

    private AiRateLimiter aiRateLimiter;

    @BeforeEach
    void setUp() {
        aiProperties = new AiProperties();
        aiProperties.setReviewRateLimit(2);
        aiProperties.setReviewRateWindowSeconds(3600);
        aiProperties.setChatRateLimit(3);
        aiProperties.setChatRateWindowSeconds(60);
        aiRateLimiter = new AiRateLimiter(stringRedisTemplate, aiProperties);
        ReflectionTestUtils.setField(aiRateLimiter, "stringRedisTemplate", stringRedisTemplate);
    }

    @Test
    void firstCallShouldSetExpireAndPass() {
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment("sports:ai:ratelimit:review:1")).thenReturn(1L);

        assertDoesNotThrow(() -> aiRateLimiter.checkReviewLimit(1L));

        verify(stringRedisTemplate).expire("sports:ai:ratelimit:review:1", 3600, TimeUnit.SECONDS);
    }

    @Test
    void callsWithinLimitShouldPass() {
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment("sports:ai:ratelimit:review:1")).thenReturn(2L);
        when(stringRedisTemplate.getExpire("sports:ai:ratelimit:review:1", TimeUnit.SECONDS)).thenReturn(3500L);

        assertDoesNotThrow(() -> aiRateLimiter.checkReviewLimit(1L));

        verify(stringRedisTemplate, never()).expire(anyString(), org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void overLimitShouldThrowWithWaitSeconds() {
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment("sports:ai:ratelimit:chat:1")).thenReturn(4L);
        when(stringRedisTemplate.getExpire("sports:ai:ratelimit:chat:1", TimeUnit.SECONDS)).thenReturn(42L, 42L);

        AiServiceException ex = assertThrows(AiServiceException.class, () -> aiRateLimiter.checkChatLimit(1L));

        assertEquals("AI 对话过于频繁：每 1 分钟最多 3 次，请 42 秒后再试", ex.getMessage());
    }

    @Test
    void redisFailureShouldFailOpen() {
        when(stringRedisTemplate.opsForValue()).thenThrow(new RuntimeException("redis down"));

        assertDoesNotThrow(() -> aiRateLimiter.checkReviewLimit(1L));
    }
}
