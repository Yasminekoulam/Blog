package com.example.blog.service;

import com.example.blog.dto.LoginRequest;
import com.example.blog.dto.RefreshRequest;
import com.example.blog.dto.RegisterRequest;
import com.example.blog.exception.EmailAlreadyExistsException;
import com.example.blog.exception.InvalidCredentialsException;
import com.example.blog.exception.InvalidRefreshTokenException;
import com.example.blog.exception.UsernameAlreadyExistsException;
import com.example.blog.model.ArticleCollection;
import com.example.blog.model.RefreshToken;
import com.example.blog.model.User;
import com.example.blog.model.enums.Role;
import com.example.blog.repository.ArticleCollectionRepository;
import com.example.blog.repository.RefreshTokenRepository;
import com.example.blog.repository.UserRepository;
import com.example.blog.security.JwtService;
import com.example.blog.security.TokenBlacklistService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Date;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private ArticleCollectionRepository articleCollectionRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtService jwtService;
    @Mock private TokenBlacklistService tokenBlacklistService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(
                userRepository, refreshTokenRepository, articleCollectionRepository, passwordEncoder,
                jwtService, tokenBlacklistService, 30);
    }

    @Test
    void registerCreatesReaderAndReturnsTokens() {
        RegisterRequest request = new RegisterRequest("alice", "alice@example.com", "password123");
        when(userRepository.existsByUsername("alice")).thenReturn(false);
        when(userRepository.existsByEmail("alice@example.com")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("hashed");
        when(jwtService.generateAccessToken(any(User.class))).thenReturn("access-token");
        when(jwtService.generateRawRefreshToken()).thenReturn("raw-refresh-token");
        when(jwtService.hashToken("raw-refresh-token")).thenReturn("hashed-refresh-token");
        when(jwtService.getAccessTokenTtlSeconds()).thenReturn(900L);

        var response = authService.register(request);

        assertThat(response.accessToken()).isEqualTo("access-token");
        assertThat(response.refreshToken()).isEqualTo("raw-refresh-token");
        verify(userRepository).save(argThat(user -> user.getRole() == Role.READER && user.getUsername().equals("alice")));
        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    @Test
    void registerCreatesDefaultFavoritesCollection() {
        RegisterRequest request = new RegisterRequest("alice", "alice@example.com", "password123");
        when(userRepository.existsByUsername("alice")).thenReturn(false);
        when(userRepository.existsByEmail("alice@example.com")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("hashed");
        when(jwtService.generateAccessToken(any(User.class))).thenReturn("access-token");
        when(jwtService.generateRawRefreshToken()).thenReturn("raw-refresh-token");
        when(jwtService.hashToken("raw-refresh-token")).thenReturn("hashed-refresh-token");
        when(jwtService.getAccessTokenTtlSeconds()).thenReturn(900L);

        authService.register(request);

        verify(articleCollectionRepository).save(argThat((ArticleCollection collection) ->
                collection.getName().equals("Favorites") && collection.isDefault()));
    }

    @Test
    void registerRejectsDuplicateUsername() {
        when(userRepository.existsByUsername("alice")).thenReturn(true);
        RegisterRequest request = new RegisterRequest("alice", "alice@example.com", "password123");

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(UsernameAlreadyExistsException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(userRepository.existsByUsername("alice")).thenReturn(false);
        when(userRepository.existsByEmail("alice@example.com")).thenReturn(true);
        RegisterRequest request = new RegisterRequest("alice", "alice@example.com", "password123");

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(EmailAlreadyExistsException.class);
    }

    @Test
    void loginSucceedsWithValidCredentials() {
        User user = new User();
        user.setUsername("alice");
        user.setPassword("hashed");
        user.setRole(Role.READER);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password123", "hashed")).thenReturn(true);
        when(jwtService.generateAccessToken(user)).thenReturn("access-token");
        when(jwtService.generateRawRefreshToken()).thenReturn("raw-refresh-token");
        when(jwtService.hashToken("raw-refresh-token")).thenReturn("hashed-refresh-token");
        when(jwtService.getAccessTokenTtlSeconds()).thenReturn(900L);

        var response = authService.login(new LoginRequest("alice", "password123"));

        assertThat(response.accessToken()).isEqualTo("access-token");
    }

    @Test
    void loginRejectsWrongPassword() {
        User user = new User();
        user.setUsername("alice");
        user.setPassword("hashed");
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "hashed")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(new LoginRequest("alice", "wrong")))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void loginRejectsUnknownUsername() {
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("ghost", "password123")))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void refreshRotatesTokenAndRevokesOldOne() {
        User user = new User();
        user.setUsername("alice");
        user.setRole(Role.READER);
        RefreshToken stored = new RefreshToken();
        stored.setUser(user);
        stored.setTokenHash("old-hash");
        stored.setRevoked(false);
        stored.setExpiresAt(LocalDateTime.now().plusDays(1));
        when(jwtService.hashToken("raw-old-token")).thenReturn("old-hash");
        when(refreshTokenRepository.findByTokenHash("old-hash")).thenReturn(Optional.of(stored));
        when(jwtService.generateAccessToken(user)).thenReturn("new-access-token");
        when(jwtService.generateRawRefreshToken()).thenReturn("raw-new-token");
        when(jwtService.hashToken("raw-new-token")).thenReturn("new-hash");
        when(jwtService.getAccessTokenTtlSeconds()).thenReturn(900L);

        var response = authService.refresh(new RefreshRequest("raw-old-token"));

        assertThat(response.accessToken()).isEqualTo("new-access-token");
        assertThat(stored.isRevoked()).isTrue();
        verify(refreshTokenRepository).save(stored);
    }

    @Test
    void refreshRejectsUnknownToken() {
        when(jwtService.hashToken("bad-token")).thenReturn("bad-hash");
        when(refreshTokenRepository.findByTokenHash("bad-hash")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.refresh(new RefreshRequest("bad-token")))
                .isInstanceOf(InvalidRefreshTokenException.class);
    }

    @Test
    void refreshRejectsAlreadyRevokedToken() {
        RefreshToken stored = new RefreshToken();
        stored.setRevoked(true);
        stored.setExpiresAt(LocalDateTime.now().plusDays(1));
        when(jwtService.hashToken("used-token")).thenReturn("used-hash");
        when(refreshTokenRepository.findByTokenHash("used-hash")).thenReturn(Optional.of(stored));

        assertThatThrownBy(() -> authService.refresh(new RefreshRequest("used-token")))
                .isInstanceOf(InvalidRefreshTokenException.class);
    }

    @Test
    void refreshRejectsExpiredToken() {
        RefreshToken stored = new RefreshToken();
        stored.setRevoked(false);
        stored.setExpiresAt(LocalDateTime.now().minusDays(1));
        when(jwtService.hashToken("expired-token")).thenReturn("expired-hash");
        when(refreshTokenRepository.findByTokenHash("expired-hash")).thenReturn(Optional.of(stored));

        assertThatThrownBy(() -> authService.refresh(new RefreshRequest("expired-token")))
                .isInstanceOf(InvalidRefreshTokenException.class);
    }

    @Test
    void logoutRevokesRefreshTokenAndBlacklistsAccessToken() {
        RefreshToken stored = new RefreshToken();
        stored.setRevoked(false);
        when(jwtService.hashToken("raw-token")).thenReturn("hash");
        when(refreshTokenRepository.findByTokenHash("hash")).thenReturn(Optional.of(stored));
        when(jwtService.isTokenValid("access-token")).thenReturn(true);
        when(jwtService.extractExpiration("access-token"))
                .thenReturn(Date.from(LocalDateTime.now().plusMinutes(10)
                        .atZone(java.time.ZoneId.systemDefault()).toInstant()));

        authService.logout("access-token", new RefreshRequest("raw-token"));

        assertThat(stored.isRevoked()).isTrue();
        verify(tokenBlacklistService).blacklist(eq("access-token"), any());
    }
}
