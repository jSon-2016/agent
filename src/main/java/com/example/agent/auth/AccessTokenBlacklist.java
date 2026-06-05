package com.example.agent.auth;

import java.time.Duration;
import java.util.Optional;

/**
 * Access Token jti 黑名单（登出后立即失效）。
 */
public interface AccessTokenBlacklist {

    void blacklist(String jti, Duration ttl);

    boolean isBlacklisted(String jti);
}
