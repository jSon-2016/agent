package com.example.agent.auth;

/**
 * Refresh Token 无效、过期或已被轮换/吊销。
 */
public class InvalidRefreshTokenException extends RuntimeException {

    public InvalidRefreshTokenException(String message) {
        super(message);
    }
}
