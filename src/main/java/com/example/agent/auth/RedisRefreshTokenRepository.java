package com.example.agent.auth;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.Collections;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Redis 实现 Refresh Token 仓库。
 */
public class RedisRefreshTokenRepository implements RefreshTokenRepository {

    private static final Logger log = LoggerFactory.getLogger(RedisRefreshTokenRepository.class);
    private static final String ACTIVE_PREFIX = "auth:refresh:active:";
    private static final String ROTATED_PREFIX = "auth:refresh:rotated:";
    private static final String FAMILY_REVOKED_PREFIX = "auth:refresh:family:revoked:";
    private static final String USER_FAMILIES_PREFIX = "auth:refresh:user:families:";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public RedisRefreshTokenRepository(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public void saveActive(String token, RefreshTokenMetadata metadata, Duration ttl) {
        setJson(ACTIVE_PREFIX + token, metadata, ttl);
    }

    @Override
    public Optional<RefreshTokenMetadata> findActive(String token) {
        return getJson(ACTIVE_PREFIX + token, RefreshTokenMetadata.class);
    }

    @Override
    public void deleteActive(String token) {
        redisTemplate.delete(ACTIVE_PREFIX + token);
    }

    @Override
    public void markRotated(String token, String familyId, Duration ttl) {
        redisTemplate.opsForValue().set(ROTATED_PREFIX + token, familyId, ttl);
    }

    @Override
    public Optional<String> findRotatedFamily(String token) {
        String familyId = redisTemplate.opsForValue().get(ROTATED_PREFIX + token);
        return Optional.ofNullable(familyId).filter(s -> !s.isBlank());
    }

    @Override
    public void revokeFamily(String familyId, Duration ttl) {
        redisTemplate.opsForValue().set(FAMILY_REVOKED_PREFIX + familyId, "1", ttl);
    }

    @Override
    public boolean isFamilyRevoked(String familyId) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(FAMILY_REVOKED_PREFIX + familyId));
    }

    @Override
    public void trackUserFamily(String userId, String familyId, Duration ttl) {
        String key = USER_FAMILIES_PREFIX + userId;
        redisTemplate.opsForSet().add(key, familyId);
        redisTemplate.expire(key, ttl);
    }

    @Override
    public Set<String> findUserFamilies(String userId) {
        Set<String> members = redisTemplate.opsForSet().members(USER_FAMILIES_PREFIX + userId);
        if (members == null || members.isEmpty()) {
            return Set.of();
        }
        return members.stream().collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public void clearUserFamilies(String userId) {
        redisTemplate.delete(USER_FAMILIES_PREFIX + userId);
    }

    private void setJson(String key, Object value, Duration ttl) {
        try {
            redisTemplate.opsForValue().set(key, objectMapper.writeValueAsString(value), ttl);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("序列化 Refresh Token 失败", e);
        }
    }

    private <T> Optional<T> getJson(String key, Class<T> type) {
        String json = redisTemplate.opsForValue().get(key);
        if (json == null || json.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.readValue(json, type));
        } catch (JsonProcessingException e) {
            log.warn("Refresh Token JSON 解析失败 key={}", key, e);
            return Optional.empty();
        }
    }
}
