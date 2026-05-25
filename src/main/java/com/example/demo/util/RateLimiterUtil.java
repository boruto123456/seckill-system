package com.example.demo.util;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class RateLimiterUtil {

    private static final String RATE_LIMIT_PREFIX = "rate_limit:";
    private static final long EXPIRE_SECONDS = 10;

    private final RedisTemplate<String, Object> redisTemplate;

    public RateLimiterUtil(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public boolean isAllowed(String key) {
        String redisKey = RATE_LIMIT_PREFIX + key;
        Boolean success = redisTemplate.opsForValue()
                .setIfAbsent(redisKey, "1", Duration.ofSeconds(EXPIRE_SECONDS));
        return Boolean.TRUE.equals(success);
    }
}
