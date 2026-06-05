package com.example.agent.auth;

import com.example.agent.config.JwtProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * 企业级 Refresh Token：轮换、盗用检测、family / 用户级吊销。
 */
@Service
public class RefreshTokenService {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenService.class);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final RefreshTokenRepository repository;
    private final JwtProperties jwtProperties;

    public RefreshTokenService(RefreshTokenRepository repository, JwtProperties jwtProperties) {
        this.repository = repository;
        this.jwtProperties = jwtProperties;
    }

    public IssuedRefreshToken issue(String userId, String deviceId, String deviceName, String clientIp) {
        String token = generateTokenValue();
        String familyId = UUID.randomUUID().toString();
        String sessionId = UUID.randomUUID().toString();
        Instant now = Instant.now();
        RefreshTokenMetadata metadata = new RefreshTokenMetadata(
                userId, familyId, sessionId,
                trimToNull(deviceId), trimToNull(deviceName),
                now, now, trimToNull(clientIp));
        Duration ttl = refreshTtl();
        repository.saveActive(token, metadata, ttl);
        repository.trackUserFamily(userId, familyId, ttl);
        return new IssuedRefreshToken(token, sessionId, familyId, jwtProperties.getRefreshTokenExpirationSeconds());
    }

    public RotationResult rotate(String refreshToken, String clientIp) {
        Optional<String> reusedFamily = repository.findRotatedFamily(refreshToken);
        if (reusedFamily.isPresent()) {
            String familyId = reusedFamily.get();
            log.warn("检测到 Refresh Token 重复使用，吊销 family={}", familyId);
            repository.revokeFamily(familyId, refreshTtl());
            throw new RefreshTokenReuseException("Refresh Token 已被使用，会话已失效，请重新登录");
        }

        RefreshTokenMetadata metadata = repository.findActive(refreshToken)
                .orElseThrow(() -> new InvalidRefreshTokenException("Refresh Token 无效或已过期"));

        if (repository.isFamilyRevoked(metadata.familyId())) {
            throw new InvalidRefreshTokenException("会话已吊销，请重新登录");
        }

        Duration ttl = refreshTtl();
        repository.markRotated(refreshToken, metadata.familyId(), ttl);
        repository.deleteActive(refreshToken);

        String newToken = generateTokenValue();
        Instant now = Instant.now();
        RefreshTokenMetadata rotated = new RefreshTokenMetadata(
                metadata.userId(),
                metadata.familyId(),
                metadata.sessionId(),
                metadata.deviceId(),
                metadata.deviceName(),
                metadata.issuedAt(),
                now,
                trimToNull(clientIp) != null ? clientIp : metadata.clientIp());
        repository.saveActive(newToken, rotated, ttl);

        return new RotationResult(metadata.userId(), newToken, metadata.sessionId(), ttl.getSeconds());
    }

    public void revoke(String refreshToken) {
        if (!StringUtils.hasText(refreshToken)) {
            return;
        }
        String trimmed = refreshToken.trim();
        repository.findActive(trimmed).ifPresent(meta -> {
            repository.deleteActive(trimmed);
            repository.revokeFamily(meta.familyId(), refreshTtl());
        });
    }

    public void revokeAllForUser(String userId) {
        Duration ttl = refreshTtl();
        Set<String> families = repository.findUserFamilies(userId);
        for (String familyId : families) {
            repository.revokeFamily(familyId, ttl);
        }
        repository.clearUserFamilies(userId);
        log.info("已吊销用户全部 Refresh 会话 userId={}, families={}", userId, families.size());
    }

    private Duration refreshTtl() {
        return Duration.ofSeconds(jwtProperties.getRefreshTokenExpirationSeconds());
    }

    private static String generateTokenValue() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String trimToNull(String s) {
        if (!StringUtils.hasText(s)) {
            return null;
        }
        return s.trim();
    }

    public record IssuedRefreshToken(String token, String sessionId, String familyId, long expiresInSeconds) {
    }

    public record RotationResult(String userId, String refreshToken, String sessionId, long refreshExpiresInSeconds) {
    }
}
