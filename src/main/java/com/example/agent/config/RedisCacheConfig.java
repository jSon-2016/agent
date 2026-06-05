package com.example.agent.config;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.jsontype.BasicPolymorphicTypeValidator;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.time.Duration;
import java.util.Map;

/**
 * Redis 缓存配置类。
 * <p>
 * 启用 Spring Cache 并配置 RedisCacheManager，为订单、RAG 检索、用户权限等
 * 业务缓存提供统一的序列化策略与 TTL 设置。
 * </p>
 */
@Configuration
@EnableCaching
public class RedisCacheConfig {

    /** 订单信息缓存名称 */
    public static final String CACHE_ORDER = "order";

    /** RAG / 知识库检索结果缓存名称 */
    public static final String CACHE_RAG = "rag";

    /** 用户权限缓存名称 */
    public static final String CACHE_USER_PERM = "userPerm";

    /**
     * 创建 Redis 缓存管理器。
     * <p>
     * 默认 TTL 30 分钟；RAG 缓存 10 分钟，用户权限缓存 1 小时。
     * </p>
     *
     * @param connectionFactory Redis 连接工厂
     * @return 配置完成的 RedisCacheManager
     */
    @Bean
    public RedisCacheManager cacheManager(RedisConnectionFactory connectionFactory) {
        // 默认缓存配置：30 分钟过期
        RedisCacheConfiguration defaults = baseConfig().entryTtl(Duration.ofMinutes(30));

        // 各业务缓存独立 TTL
        Map<String, RedisCacheConfiguration> perCache = Map.of(
                CACHE_ORDER, baseConfig().entryTtl(Duration.ofMinutes(30)),
                CACHE_RAG, baseConfig().entryTtl(Duration.ofMinutes(10)),
                CACHE_USER_PERM, baseConfig().entryTtl(Duration.ofHours(1))
        );

        return RedisCacheManager.builder(connectionFactory)
                .cacheDefaults(defaults)
                .withInitialCacheConfigurations(perCache)
                .transactionAware() // 支持事务内缓存一致性
                .build();
    }

    /**
     * 构建基础 Redis 缓存序列化配置。
     * <p>
     * Key 使用 String 序列化，Value 使用 Jackson JSON 并启用多态类型信息，
     * 以正确反序列化复杂对象及 Java 8 时间类型。
     * </p>
     *
     * @return 基础 RedisCacheConfiguration
     */
    private RedisCacheConfiguration baseConfig() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule()); // 支持 LocalDateTime 等类型
        // 启用默认多态类型信息，避免反序列化时类型丢失
        mapper.activateDefaultTyping(
                BasicPolymorphicTypeValidator.builder().allowIfBaseType(Object.class).build(),
                ObjectMapper.DefaultTyping.NON_FINAL,
                JsonTypeInfo.As.PROPERTY);

        GenericJackson2JsonRedisSerializer serializer = new GenericJackson2JsonRedisSerializer(mapper);

        return RedisCacheConfiguration.defaultCacheConfig()
                .serializeKeysWith(RedisSerializationContext.SerializationPair.fromSerializer(new StringRedisSerializer()))
                .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(serializer))
                .disableCachingNullValues(); // 不缓存 null，避免缓存穿透误判
    }
}
