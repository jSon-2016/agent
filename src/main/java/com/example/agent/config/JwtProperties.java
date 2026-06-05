package com.example.agent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT 双 Token 企业级配置（agent.jwt）。
 */
@ConfigurationProperties(prefix = "agent.jwt")
public class JwtProperties {

    private String secret = "change-me-in-production-use-env-JWT_SECRET";

    /** Access Token 有效期（秒），默认 15 分钟 */
    private long accessTokenExpirationSeconds = 900;

    /** Refresh Token 有效期（秒），默认 7 天 */
    private long refreshTokenExpirationSeconds = 604800;

    /** Refresh Token 写入 HttpOnly Cookie（推荐生产开启） */
    private boolean refreshCookieEnabled = true;

    private String refreshCookieName = "refresh_token";

    /** 生产 HTTPS 环境设为 true */
    private boolean refreshCookieSecure = false;

    /** Lax / Strict / None */
    private String refreshCookieSameSite = "Lax";

    private String refreshCookiePath = "/api/auth";

    /** 登出时将 Access Token jti 加入黑名单 */
    private boolean accessBlacklistEnabled = true;

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public long getAccessTokenExpirationSeconds() {
        return accessTokenExpirationSeconds;
    }

    public void setAccessTokenExpirationSeconds(long accessTokenExpirationSeconds) {
        this.accessTokenExpirationSeconds = accessTokenExpirationSeconds;
    }

    public long getRefreshTokenExpirationSeconds() {
        return refreshTokenExpirationSeconds;
    }

    public void setRefreshTokenExpirationSeconds(long refreshTokenExpirationSeconds) {
        this.refreshTokenExpirationSeconds = refreshTokenExpirationSeconds;
    }

    public boolean isRefreshCookieEnabled() {
        return refreshCookieEnabled;
    }

    public void setRefreshCookieEnabled(boolean refreshCookieEnabled) {
        this.refreshCookieEnabled = refreshCookieEnabled;
    }

    public String getRefreshCookieName() {
        return refreshCookieName;
    }

    public void setRefreshCookieName(String refreshCookieName) {
        this.refreshCookieName = refreshCookieName;
    }

    public boolean isRefreshCookieSecure() {
        return refreshCookieSecure;
    }

    public void setRefreshCookieSecure(boolean refreshCookieSecure) {
        this.refreshCookieSecure = refreshCookieSecure;
    }

    public String getRefreshCookieSameSite() {
        return refreshCookieSameSite;
    }

    public void setRefreshCookieSameSite(String refreshCookieSameSite) {
        this.refreshCookieSameSite = refreshCookieSameSite;
    }

    public String getRefreshCookiePath() {
        return refreshCookiePath;
    }

    public void setRefreshCookiePath(String refreshCookiePath) {
        this.refreshCookiePath = refreshCookiePath;
    }

    public boolean isAccessBlacklistEnabled() {
        return accessBlacklistEnabled;
    }

    public void setAccessBlacklistEnabled(boolean accessBlacklistEnabled) {
        this.accessBlacklistEnabled = accessBlacklistEnabled;
    }
}
