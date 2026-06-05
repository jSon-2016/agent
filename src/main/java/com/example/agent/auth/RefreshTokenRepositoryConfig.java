package com.example.agent.auth;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

@Configuration
public class RefreshTokenRepositoryConfig {

    @Bean
    @ConditionalOnBean(StringRedisTemplate.class)
    RefreshTokenRepository redisRefreshTokenRepository(StringRedisTemplate redisTemplate) {
        return new RedisRefreshTokenRepository(redisTemplate);
    }

    @Bean
    @ConditionalOnMissingBean(RefreshTokenRepository.class)
    RefreshTokenRepository inMemoryRefreshTokenRepository() {
        return new InMemoryRefreshTokenRepository();
    }
}
