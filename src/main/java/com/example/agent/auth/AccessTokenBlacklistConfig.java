package com.example.agent.auth;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

@Configuration
public class AccessTokenBlacklistConfig {

    @Bean
    @ConditionalOnBean(StringRedisTemplate.class)
    AccessTokenBlacklist redisAccessTokenBlacklist(StringRedisTemplate redisTemplate) {
        return new RedisAccessTokenBlacklist(redisTemplate);
    }

    @Bean
    @ConditionalOnMissingBean(AccessTokenBlacklist.class)
    AccessTokenBlacklist inMemoryAccessTokenBlacklist() {
        return new InMemoryAccessTokenBlacklist();
    }
}
