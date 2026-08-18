package com.example.blog.security;

import com.example.blog.model.User;
import com.example.blog.model.enums.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private static final String SECRET = "test-secret-key-that-is-long-enough-for-hs256-signing!!";

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(SECRET, 15);
    }

    @Test
    void generatesTokenContainingUsernameAndRole() {
        User user = new User();
        user.setUsername("alice");
        user.setRole(Role.READER);

        String token = jwtService.generateAccessToken(user);

        assertThat(jwtService.extractUsername(token)).isEqualTo("alice");
        assertThat(jwtService.extractRole(token)).isEqualTo("READER");
        assertThat(jwtService.isTokenValid(token)).isTrue();
    }

    @Test
    void rejectsTokenSignedWithADifferentSecret() {
        User user = new User();
        user.setUsername("alice");
        user.setRole(Role.READER);
        JwtService otherService = new JwtService("a-completely-different-secret-key-value-here!!", 15);
        String token = otherService.generateAccessToken(user);

        assertThat(jwtService.isTokenValid(token)).isFalse();
    }

    @Test
    void rejectsExpiredToken() {
        JwtService expiredService = new JwtService(SECRET, -1);
        User user = new User();
        user.setUsername("alice");
        user.setRole(Role.READER);
        String token = expiredService.generateAccessToken(user);

        assertThat(expiredService.isTokenValid(token)).isFalse();
    }

    @Test
    void generatesUniqueRawRefreshTokens() {
        String first = jwtService.generateRawRefreshToken();
        String second = jwtService.generateRawRefreshToken();

        assertThat(first).isNotEqualTo(second);
        assertThat(first).isNotBlank();
    }

    @Test
    void hashesTokenDeterministically() {
        String raw = "some-refresh-token-value";

        assertThat(jwtService.hashToken(raw)).isEqualTo(jwtService.hashToken(raw));
        assertThat(jwtService.hashToken(raw)).hasSize(64);
    }

    @Test
    void exposesConfiguredAccessTokenTtlInSeconds() {
        assertThat(jwtService.getAccessTokenTtlSeconds()).isEqualTo(900L);
    }
}
