package com.example.agent.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class TokenResponse {
    private int code = 200;
    private String accessToken;
    /** Cookie 模式下为 null，Refresh 仅存 HttpOnly Cookie */
    private String refreshToken;
    private String tokenType = "Bearer";
    private String userId;
    private String role;
    private long expiresInSeconds;
    private long refreshExpiresInSeconds;
    /** 服务端会话 ID（多设备管理） */
    private String sessionId;
    /** true 表示 refresh 在 HttpOnly Cookie，不在 body */
    private boolean refreshTokenInCookie;

    public static TokenResponse of(String accessToken,
                                   String refreshToken,
                                   String userId,
                                   String role,
                                   long expiresInSeconds,
                                   long refreshExpiresInSeconds,
                                   String sessionId,
                                   boolean refreshTokenInCookie) {
        return new TokenResponse(
                200,
                accessToken,
                refreshToken,
                "Bearer",
                userId,
                role,
                expiresInSeconds,
                refreshExpiresInSeconds,
                sessionId,
                refreshTokenInCookie);
    }

    public static TokenResponse profile(String userId, String role) {
        return new TokenResponse(200, null, null, "Bearer", userId, role, 0, 0, null, false);
    }
}
