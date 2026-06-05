package com.example.agent.controller;

import com.example.agent.dto.AgentResponse;
import com.example.agent.dto.LoginRequest;
import com.example.agent.dto.RefreshTokenRequest;
import com.example.agent.dto.TokenResponse;
import com.example.agent.security.AgentUserDetails;
import com.example.agent.security.JwtAuthenticationFilter;
import com.example.agent.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 企业级认证：双 Token、HttpOnly Refresh Cookie、登出黑名单、全设备登出。
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public TokenResponse login(@RequestBody LoginRequest request,
                               HttpServletRequest httpRequest,
                               HttpServletResponse httpResponse) {
        if (!StringUtils.hasText(request.getUserId()) || !StringUtils.hasText(request.getPassword())) {
            throw new IllegalArgumentException("userId 与 password 不能为空");
        }
        return authService.login(request, httpRequest, httpResponse);
    }

    @PostMapping("/refresh")
    public TokenResponse refresh(@RequestBody(required = false) RefreshTokenRequest request,
                                 HttpServletRequest httpRequest,
                                 HttpServletResponse httpResponse) {
        String refreshToken = authService.resolveRefreshToken(
                httpRequest, request != null ? request.getRefreshToken() : null);
        if (!StringUtils.hasText(refreshToken)) {
            throw new IllegalArgumentException("缺少 Refresh Token（Cookie 或 body）");
        }
        return authService.refresh(refreshToken, httpRequest, httpResponse);
    }

    @PostMapping("/logout")
    public AgentResponse logout(@RequestBody(required = false) RefreshTokenRequest request,
                                HttpServletRequest httpRequest,
                                HttpServletResponse httpResponse) {
        String refreshToken = authService.resolveRefreshToken(
                httpRequest, request != null ? request.getRefreshToken() : null);
        authService.logout(refreshToken, httpRequest.getHeader(JwtAuthenticationFilter.AUTHORIZATION_HEADER), httpResponse);
        return AgentResponse.success("已登出");
    }

    /** 吊销当前用户所有 Refresh 会话（其它设备一并下线） */
    @PostMapping("/logout-all")
    public AgentResponse logoutAll(HttpServletRequest httpRequest,
                                   HttpServletResponse httpResponse,
                                   @AuthenticationPrincipal AgentUserDetails user) {
        if (user == null) {
            throw new org.springframework.security.access.AccessDeniedException("未登录");
        }
        authService.logoutAll(user.getUsername(),
                httpRequest.getHeader(JwtAuthenticationFilter.AUTHORIZATION_HEADER),
                httpResponse);
        return AgentResponse.success("已登出全部设备");
    }

    @GetMapping("/me")
    public TokenResponse me(@AuthenticationPrincipal AgentUserDetails user) {
        if (user == null) {
            throw new org.springframework.security.access.AccessDeniedException("未登录");
        }
        return TokenResponse.profile(user.getUsername(), user.getUser().getRole());
    }
}
