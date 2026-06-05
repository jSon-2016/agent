package com.example.agent.auth;

import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;

public class RedisAccessTokenBlacklist implements AccessTokenBlacklist {

    private static final String PREFIX = "auth:access:blacklist:";

    private final StringRedisTemplate redisTemplate;

    public RedisAccessTokenBlacklist(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public void blacklist(String jti, Duration ttl) {
        if (jti == null || jti.isBlank()) {
            return;
        }
        redisTemplate.opsForValue().set(PREFIX + jti, "1", ttl);
    }

    @Override
    public boolean isBlacklisted(String jti) {
        if (jti == null || jti.isBlank()) {
            return false;
        }
        return Boolean.TRUE.equals(redisTemplate.hasKey(PREFIX + jti));
    }
}
