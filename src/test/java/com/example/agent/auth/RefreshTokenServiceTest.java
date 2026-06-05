package com.example.agent.auth;

import com.example.agent.config.JwtProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RefreshTokenServiceTest {

    private RefreshTokenService refreshTokenService;
    private RefreshTokenRepository repository;

    @BeforeEach
    void setUp() {
        JwtProperties props = new JwtProperties();
        props.setRefreshTokenExpirationSeconds(3600);
        repository = new InMemoryRefreshTokenRepository();
        refreshTokenService = new RefreshTokenService(repository, props);
    }

    @Test
    void issueAndRotate_returnsNewToken() {
        var issued = refreshTokenService.issue("user1", "d1", "Web", "127.0.0.1");
        assertNotBlank(issued.token());

        var rotated = refreshTokenService.rotate(issued.token(), "127.0.0.1");
        assertEquals("user1", rotated.userId());
        assertNotBlank(rotated.refreshToken());
        assertTrue(!rotated.refreshToken().equals(issued.token()));
    }

    @Test
    void rotate_reusingOldToken_triggersReuseException() {
        var issued = refreshTokenService.issue("user1", null, null, null);
        refreshTokenService.rotate(issued.token(), null);
        assertThrows(RefreshTokenReuseException.class, () -> refreshTokenService.rotate(issued.token(), null));
    }

    @Test
    void revokeAllForUser_revokesFamily() {
        var issued = refreshTokenService.issue("user1", null, null, null);
        refreshTokenService.revokeAllForUser("user1");
        assertThrows(InvalidRefreshTokenException.class, () -> refreshTokenService.rotate(issued.token(), null));
    }

    private static void assertNotBlank(String value) {
        assertTrue(value != null && !value.isBlank());
    }
}
