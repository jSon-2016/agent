package com.example.agent.security;

import com.example.agent.config.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Access Token（JWT）签发与解析；含 jti 供登出黑名单使用。
 */
@Service
public class JwtService {

    public static final String CLAIM_TOKEN_TYPE = "typ";
    public static final String TOKEN_TYPE_ACCESS = "access";

    private final JwtProperties properties;
    private final SecretKey signingKey;

    public JwtService(JwtProperties properties) {
        this.properties = properties;
        this.signingKey = Keys.hmacShaKeyFor(properties.getSecret().getBytes(StandardCharsets.UTF_8));
    }

    public TokenIssueResult generateAccessToken(AgentUserDetails userDetails) {
        Instant now = Instant.now();
        Instant exp = now.plusSeconds(properties.getAccessTokenExpirationSeconds());
        String jti = UUID.randomUUID().toString();
        String roles = userDetails.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.joining(","));

        String token = Jwts.builder()
                .id(jti)
                .subject(userDetails.getUsername())
                .claim("roles", roles)
                .claim(CLAIM_TOKEN_TYPE, TOKEN_TYPE_ACCESS)
                .issuedAt(Date.from(now))
                .expiration(Date.from(exp))
                .signWith(signingKey)
                .compact();

        return new TokenIssueResult(token, jti, Duration.between(now, exp));
    }

    public String extractUserId(String token) {
        return parseClaims(token).getSubject();
    }

    public String extractJti(String token) {
        return parseClaims(token).getId();
    }

    public Duration remainingTtl(String token) {
        Claims claims = parseClaims(token);
        long millis = claims.getExpiration().getTime() - System.currentTimeMillis();
        return Duration.ofMillis(Math.max(millis, 0));
    }

    public boolean isAccessToken(String token) {
        try {
            String typ = parseClaims(token).get(CLAIM_TOKEN_TYPE, String.class);
            return TOKEN_TYPE_ACCESS.equals(typ);
        } catch (Exception e) {
            return false;
        }
    }

    public boolean isTokenValid(String token, UserDetails userDetails) {
        if (!isAccessToken(token)) {
            return false;
        }
        String userId = extractUserId(token);
        return userId.equals(userDetails.getUsername()) && !isTokenExpired(token);
    }

    private boolean isTokenExpired(String token) {
        return parseClaims(token).getExpiration().before(new Date());
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public record TokenIssueResult(String token, String jti, Duration ttl) {
    }
}
