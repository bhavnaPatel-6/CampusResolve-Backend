package com.campusResolve.service;

import com.campusResolve.common.AppException;
import com.campusResolve.dto.LoginRequest;
import com.campusResolve.dto.RefreshRequest;
import com.campusResolve.entity.RefreshToken;
import com.campusResolve.entity.User;
import com.campusResolve.enums.Role;
import com.campusResolve.repository.RefreshTokenRepository;
import com.campusResolve.repository.UserRepository;
import com.campusResolve.security.JWTService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthServiceTest {

    private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;
    private JWTService jwtService;
    private RefreshTokenRepository refreshTokenRepository;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        jwtService = mock(JWTService.class);
        refreshTokenRepository = mock(RefreshTokenRepository.class);
        authService = new AuthService(userRepository, passwordEncoder, jwtService,
                refreshTokenRepository, 86_400_000);
        when(jwtService.generateToken(any(User.class))).thenReturn("access-token");
        when(jwtService.getAccessTtlSeconds()).thenReturn(3600L);
    }

    @Test
    void loginIssuesRefreshTokenAndStoresOnlyItsHash() {
        User user = new User("Student", "student@example.test", "password-hash", Role.USER);
        when(userRepository.findByEmail("student@example.test")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password", "password-hash")).thenReturn(true);

        var response = authService.login(new LoginRequest("student@example.test", "password"));

        assertNotNull(response.refreshToken());
        assertNotEquals("access-token", response.refreshToken());
        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    @Test
    void refreshRotatesTokenAndRevokesThePreviousOne() {
        User user = new User("Student", "student@example.test", "password-hash", Role.USER);
        RefreshToken oldToken = new RefreshToken(user, "stored-hash", Instant.now().plusSeconds(120));
        when(refreshTokenRepository.findByTokenHashForUpdate(anyString())).thenReturn(Optional.of(oldToken));

        var response = authService.refresh(new RefreshRequest("one-time-refresh-token"));

        assertNotNull(oldToken.getRevokedAt());
        assertNotEquals("one-time-refresh-token", response.refreshToken());
        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    @Test
    void refreshRejectsExpiredToken() {
        User user = new User("Student", "student@example.test", "password-hash", Role.USER);
        RefreshToken expired = new RefreshToken(user, "stored-hash", Instant.now().minusSeconds(1));
        when(refreshTokenRepository.findByTokenHashForUpdate(anyString())).thenReturn(Optional.of(expired));

        assertThrows(AppException.class, () -> authService.refresh(
                new RefreshRequest("expired-refresh-token")));
    }
}
