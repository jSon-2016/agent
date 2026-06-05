package com.example.agent.security;

import com.example.agent.auth.AccessTokenBlacklist;
import com.example.agent.config.JwtProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Bearer Access Token 校验 + jti 黑名单。
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    public static final String AUTHORIZATION_HEADER = "Authorization";
    public static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final AgentUserDetailsService userDetailsService;
    private final AccessTokenBlacklist accessTokenBlacklist;
    private final JwtProperties jwtProperties;

    public JwtAuthenticationFilter(JwtService jwtService,
                                   AgentUserDetailsService userDetailsService,
                                   AccessTokenBlacklist accessTokenBlacklist,
                                   JwtProperties jwtProperties) {
        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
        this.accessTokenBlacklist = accessTokenBlacklist;
        this.jwtProperties = jwtProperties;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if (SecurityContextHolder.getContext().getAuthentication() == null) {
            String token = resolveToken(request);
            if (StringUtils.hasText(token)) {
                try {
                    if (jwtProperties.isAccessBlacklistEnabled()) {
                        String jti = jwtService.extractJti(token);
                        if (accessTokenBlacklist.isBlacklisted(jti)) {
                            filterChain.doFilter(request, response);
                            return;
                        }
                    }
                    String userId = jwtService.extractUserId(token);
                    UserDetails userDetails = userDetailsService.loadUserByUsername(userId);
                    if (jwtService.isTokenValid(token, userDetails)) {
                        var authentication = new UsernamePasswordAuthenticationToken(
                                userDetails, null, userDetails.getAuthorities());
                        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(authentication);
                    }
                } catch (Exception ignored) {
                    // 无效 token 不设置认证
                }
            }
        }
        filterChain.doFilter(request, response);
    }

    private String resolveToken(HttpServletRequest request) {
        String header = request.getHeader(AUTHORIZATION_HEADER);
        if (StringUtils.hasText(header) && header.startsWith(BEARER_PREFIX)) {
            return header.substring(BEARER_PREFIX.length()).trim();
        }
        return null;
    }
}
