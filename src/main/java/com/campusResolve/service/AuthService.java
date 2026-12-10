package com.campusResolve.service;

import com.campusResolve.common.AppException;
import com.campusResolve.dto.AuthResponse;
import com.campusResolve.dto.ChangePasswordRequest;
import com.campusResolve.dto.LoginRequest;
import com.campusResolve.dto.RefreshRequest;
import com.campusResolve.dto.StudentProfileUpdateRequest;
import com.campusResolve.dto.UserResponse;
import com.campusResolve.entity.RefreshToken;
import com.campusResolve.entity.User;
import com.campusResolve.enums.AccountStatus;
import com.campusResolve.enums.Role;
import com.campusResolve.repository.RefreshTokenRepository;
import com.campusResolve.repository.UserRepository;
import com.campusResolve.security.AuthUser;
import com.campusResolve.security.JWTService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JWTService jwtService;
    private final RefreshTokenRepository refreshTokenRepository;
    private final long refreshTtlMs;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JWTService jwtService,
                       RefreshTokenRepository refreshTokenRepository,
                       @Value("${app.jwt.refresh-expiration-ms:2592000000}") long refreshTtlMs) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshTokenRepository = refreshTokenRepository;
        this.refreshTtlMs = refreshTtlMs;
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.email().trim().toLowerCase())
                .orElseThrow(AppException::invalidCredentials);

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw AppException.invalidCredentials();
        }
        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            throw AppException.forbidden("ACCOUNT_NOT_ACTIVE", "This account is not active");
        }
        return createAuthResponse(user, Instant.now());
    }

    @Transactional
    public AuthResponse refresh(RefreshRequest request) {
        Instant now = Instant.now();
        RefreshToken current = refreshTokenRepository.findByTokenHashForUpdate(hash(request.refreshToken()))
                .filter(token -> token.getRevokedAt() == null && token.getExpiresAt().isAfter(now))
                .orElseThrow(() -> AppException.unauthorized(
                        "INVALID_REFRESH_TOKEN", "Refresh token is invalid or expired"));
        User user = current.getUser();
        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            current.revoke(now);
            throw AppException.forbidden("ACCOUNT_NOT_ACTIVE", "This account is not active");
        }
        current.revoke(now);
        return createAuthResponse(user, now);
    }

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> AppException.notFound("USER_NOT_FOUND", "User was not found"));
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw AppException.invalidCredentials();
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw AppException.badRequest("PASSWORD_UNCHANGED",
                    "The new password must be different from the current password");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        refreshTokenRepository.revokeAllForUser(userId, Instant.now());
    }

    @Transactional(readOnly = true)
    public UserResponse me(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> AppException.notFound("USER_NOT_FOUND", "User not found"));
        return UserResponse.from(user);
    }

    @Transactional
    public UserResponse updateStudentProfile(AuthUser auth, StudentProfileUpdateRequest request) {
        if (auth.role() != Role.USER) {
            throw AppException.forbidden("PROFILE_UPDATE_NOT_ALLOWED",
                    "Only students can update branch and year in their profile");
        }
        User user = userRepository.findById(auth.id())
                .orElseThrow(() -> AppException.notFound("USER_NOT_FOUND", "User not found"));
        user.setBranch(request.branch().trim());
        user.setYearOfStudy(request.yearOfStudy().trim());
        if (request.mobileNumber() != null) {
            user.setMobileNumber(request.mobileNumber().trim());
        }
        if (request.studentCategory() != null) {
            throw AppException.forbidden("STUDENT_CATEGORY_UPDATE_NOT_ALLOWED",
                    "Only a Super Admin can update student category");
        }
        return UserResponse.from(userRepository.save(user));
    }

    private AuthResponse createAuthResponse(User user, Instant now) {
        byte[] random = new byte[32];
        secureRandom.nextBytes(random);
        String rawRefreshToken = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
        refreshTokenRepository.save(new RefreshToken(user, hash(rawRefreshToken), now.plusMillis(refreshTtlMs)));
        return new AuthResponse(jwtService.generateToken(user), "Bearer",
                jwtService.getAccessTtlSeconds(), rawRefreshToken, refreshTtlMs / 1000,
                UserResponse.from(user));
    }

    private String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is required by the Java runtime", ex);
        }
    }
}