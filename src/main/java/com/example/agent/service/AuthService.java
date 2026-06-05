package com.example.agent.service;

import com.example.agent.auth.AccessTokenBlacklist;
import com.example.agent.auth.ClientIpResolver;
import com.example.agent.auth.RefreshTokenCookieService;
import com.example.agent.auth.RefreshTokenService;
import com.example.agent.config.JwtProperties;
import com.example.agent.dto.LoginRequest;
import com.example.agent.dto.TokenResponse;
import com.example.agent.security.AgentUserDetails;
import com.example.agent.security.AgentUserDetailsService;
import com.example.agent.security.JwtService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 企业级双 Token：Access JWT + HttpOnly Refresh Cookie、黑名单、盗用检测。
 */
@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;
    private final RefreshTokenService refreshTokenService;
    private final RefreshTokenCookieService cookieService;
    private final AccessTokenBlacklist accessTokenBlacklist;
    private final AgentUserDetailsService userDetailsService;

    public AuthService(AuthenticationManager authenticationManager,
                       JwtService jwtService,
                       JwtProperties jwtProperties,
                       RefreshTokenService refreshTokenService,
                       RefreshTokenCookieService cookieService,
                       AccessTokenBlacklist accessTokenBlacklist,
                       AgentUserDetailsService userDetailsService) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.jwtProperties = jwtProperties;
        this.refreshTokenService = refreshTokenService;
        this.cookieService = cookieService;
        this.accessTokenBlacklist = accessTokenBlacklist;
        this.userDetailsService = userDetailsService;
    }

    public TokenResponse login(LoginRequest request, HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getUserId().trim(), request.getPassword()));
        AgentUserDetails userDetails = (AgentUserDetails) authentication.getPrincipal();
        return issueTokenPair(userDetails, request.getDeviceId(), request.getDeviceName(),
                ClientIpResolver.resolve(httpRequest), httpResponse);
    }

    public TokenResponse refresh(String refreshToken, HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        RefreshTokenService.RotationResult rotated = refreshTokenService.rotate(
                refreshToken, ClientIpResolver.resolve(httpRequest));
        AgentUserDetails userDetails = (AgentUserDetails) userDetailsService.loadUserByUsername(rotated.userId());
        JwtService.TokenIssueResult access = jwtService.generateAccessToken(userDetails);
        writeRefreshCookie(httpResponse, rotated.refreshToken(), rotated.refreshExpiresInSeconds());
        return buildResponse(access, userDetails, null, rotated.refreshExpiresInSeconds());
    }

    public void logout(String refreshToken, String accessToken, HttpServletResponse httpResponse) {
        blacklistAccessToken(accessToken);
        refreshTokenService.revoke(refreshToken);
        cookieService.clear(httpResponse);
    }

    public void logoutAll(String userId, String accessToken, HttpServletResponse httpResponse) {
        blacklistAccessToken(accessToken);
        refreshTokenService.revokeAllForUser(userId);
        cookieService.clear(httpResponse);
    }

    public String resolveRefreshToken(HttpServletRequest request, String bodyRefreshToken) {
        String fromCookie = cookieService.read(request);
        if (StringUtils.hasText(fromCookie)) {
            return fromCookie.trim();
        }
        return StringUtils.hasText(bodyRefreshToken) ? bodyRefreshToken.trim() : null;
    }

    private TokenResponse issueTokenPair(AgentUserDetails userDetails,
                                         String deviceId,
                                         String deviceName,
                                         String clientIp,
                                         HttpServletResponse httpResponse) {
        JwtService.TokenIssueResult access = jwtService.generateAccessToken(userDetails);
        RefreshTokenService.IssuedRefreshToken refresh = refreshTokenService.issue(
                userDetails.getUsername(), deviceId, deviceName, clientIp);
        writeRefreshCookie(httpResponse, refresh.token(), refresh.expiresInSeconds());
        return buildResponse(access, userDetails, refresh.sessionId(), refresh.expiresInSeconds());
    }

    private void writeRefreshCookie(HttpServletResponse response, String refreshToken, long maxAgeSeconds) {
        cookieService.write(response, refreshToken, maxAgeSeconds);
    }

    private TokenResponse buildResponse(JwtService.TokenIssueResult access,
                                        AgentUserDetails userDetails,
                                        String sessionId,
                                        long refreshExpiresInSeconds) {
        TokenResponse resp = TokenResponse.of(
                access.token(),
                null,
                userDetails.getUsername(),
                userDetails.getUser().getRole(),
                jwtProperties.getAccessTokenExpirationSeconds(),
                refreshExpiresInSeconds,
                sessionId,
                jwtProperties.isRefreshCookieEnabled());
        return resp;
    }

    private void blacklistAccessToken(String accessToken) {
        if (!jwtProperties.isAccessBlacklistEnabled() || !StringUtils.hasText(accessToken)) {
            return;
        }
        try {
            String bearer = accessToken.startsWith("Bearer ") ? accessToken.substring(7).trim() : accessToken.trim();
            if (!jwtService.isAccessToken(bearer)) {
                return;
            }
            String jti = jwtService.extractJti(bearer);
            accessTokenBlacklist.blacklist(jti, jwtService.remainingTtl(bearer));
        } catch (Exception ignored) {
            // 过期或 malformed token 忽略
        }
    }
}
