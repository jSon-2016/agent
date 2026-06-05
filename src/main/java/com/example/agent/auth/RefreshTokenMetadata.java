package com.example.agent.auth;

import java.time.Instant;

/**
 * Refresh Token 服务端元数据（含会话与设备信息）。
 */
public record RefreshTokenMetadata(
        String userId,
        String familyId,
        String sessionId,
        String deviceId,
        String deviceName,
        Instant issuedAt,
        Instant lastUsedAt,
        String clientIp
) {
    public RefreshTokenMetadata withLastUsed(Instant at) {
        return new RefreshTokenMetadata(
                userId, familyId, sessionId, deviceId, deviceName, issuedAt, at, clientIp);
    }
}
