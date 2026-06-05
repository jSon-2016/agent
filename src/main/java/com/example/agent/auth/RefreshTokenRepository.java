package com.example.agent.auth;

import java.time.Duration;
import java.util.Optional;
import java.util.Set;

/**
 * Refresh Token 企业级存储：活跃 token、轮换 tombstone、family / 用户会话索引。
 */
public interface RefreshTokenRepository {

    void saveActive(String token, RefreshTokenMetadata metadata, Duration ttl);

    Optional<RefreshTokenMetadata> findActive(String token);

    void deleteActive(String token);

    /** 轮换后标记旧 token 已使用（用于盗用检测） */
    void markRotated(String token, String familyId, Duration ttl);

    Optional<String> findRotatedFamily(String token);

    void revokeFamily(String familyId, Duration ttl);

    boolean isFamilyRevoked(String familyId);

    void trackUserFamily(String userId, String familyId, Duration ttl);

    Set<String> findUserFamilies(String userId);

    void clearUserFamilies(String userId);
}
