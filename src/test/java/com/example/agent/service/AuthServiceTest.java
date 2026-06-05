package com.example.agent.service;

import com.example.agent.auth.AccessTokenBlacklist;
import com.example.agent.auth.RefreshTokenCookieService;
import com.example.agent.auth.RefreshTokenService;
import com.example.agent.config.JwtProperties;
import com.example.agent.dto.LoginRequest;
import com.example.agent.entity.User;
import com.example.agent.security.AgentUserDetails;
import com.example.agent.security.AgentUserDetailsService;
import com.example.agent.security.JwtService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private AuthenticationManager authenticationManager;
    @Mock
    private JwtService jwtService;
    @Mock
    private RefreshTokenService refreshTokenService;
    @Mock
    private RefreshTokenCookieService cookieService;
    @Mock
    private AccessTokenBlacklist accessTokenBlacklist;
    @Mock
    private AgentUserDetailsService userDetailsService;
    @Mock
    private HttpServletRequest httpRequest;
    @Mock
    private HttpServletResponse httpResponse;

    private AuthService authService;
    private JwtProperties jwtProperties;

    @BeforeEach
    void setUp() {
        jwtProperties = new JwtProperties();
        jwtProperties.setRefreshCookieEnabled(true);
        authService = new AuthService(
                authenticationManager,
                jwtService,
                jwtProperties,
                refreshTokenService,
                cookieService,
                accessTokenBlacklist,
                userDetailsService);
    }

    @Test
    void login_setsCookieAndReturnsAccessToken() {
        AgentUserDetails userDetails = userDetails("VIP");
        LoginRequest req = new LoginRequest();
        req.setUserId("vip01");
        req.setPassword("123456");
        req.setDeviceId("device-1");

        when(authenticationManager.authenticate(any())).thenReturn(
                new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities()));
        when(jwtService.generateAccessToken(userDetails)).thenReturn(
                new JwtService.TokenIssueResult("access-1", "jti-1", java.time.Duration.ofMinutes(15)));
        when(refreshTokenService.issue(eq("vip01"), eq("device-1"), any(), any())).thenReturn(
                new RefreshTokenService.IssuedRefreshToken("refresh-1", "session-1", "family-1", 604800));

        var res = authService.login(req, httpRequest, httpResponse);

        assertEquals("access-1", res.getAccessToken());
        assertTrue(res.isRefreshTokenInCookie());
        verify(cookieService).write(httpResponse, "refresh-1", 604800);
    }

    private static AgentUserDetails userDetails(String role) {
        User user = new User();
        user.setId(1L);
        user.setUserId("vip01");
        user.setRole(role);
        user.setPassword("x");
        return new AgentUserDetails(user);
    }
}
