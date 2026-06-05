package com.example.agent.auth;

/**
 * 检测到已轮换 Refresh Token 被重复使用（疑似盗号）。
 */
public class RefreshTokenReuseException extends RuntimeException {

    public RefreshTokenReuseException(String message) {
        super(message);
    }
}
