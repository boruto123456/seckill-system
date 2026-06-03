package com.example.demo.util;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

@Component
public class RateLimiterUtil {

    private static final String RATE_LIMIT_PREFIX = "rate_limit:";
    private static final int DEFAULT_MAX_CONCURRENT = 50;

    private final RedisTemplate<String, Object> redisTemplate;

    public RateLimiterUtil(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public boolean tryAcquire(String key) {
        return tryAcquire(key, DEFAULT_MAX_CONCURRENT);
    }

    public boolean tryAcquire(String key, int maxConcurrent) {
        String redisKey = RATE_LIMIT_PREFIX + key;
        Long count = redisTemplate.opsForValue().increment(redisKey);
        if (count == null) {
            return false;
        }
        if (count > maxConcurrent) {
            redisTemplate.opsForValue().decrement(redisKey);
            return false;
        }
        return true;
    }

    public void release(String key) {
        String redisKey = RATE_LIMIT_PREFIX + key;
        redisTemplate.opsForValue().decrement(redisKey);
    }
}
