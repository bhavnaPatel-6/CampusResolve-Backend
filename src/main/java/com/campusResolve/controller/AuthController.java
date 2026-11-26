package com.campusResolve.controller;

import com.campusResolve.common.ApiResponse;
import com.campusResolve.common.AppException;
import com.campusResolve.dto.AuthResponse;
import com.campusResolve.dto.CompletePasswordSetupRequest;
import com.campusResolve.dto.LoginRequest;
import com.campusResolve.dto.RequestPasswordSetupOtpRequest;
import com.campusResolve.dto.RefreshRequest;
import com.campusResolve.dto.UserResponse;
import com.campusResolve.security.AuthUser;
import com.campusResolve.service.AuthService;
import com.campusResolve.service.PasswordSetupService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final PasswordSetupService passwordSetupService;

    public AuthController(AuthService authService, PasswordSetupService passwordSetupService) {
        this.authService = authService;
        this.passwordSetupService = passwordSetupService;
    }

    @PostMapping("/login")
    public ApiResponse<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok(authService.login(request));
    }

    @PostMapping("/refresh")
    public ApiResponse<AuthResponse> refresh(@Valid @RequestBody RefreshRequest request) {
        return ApiResponse.ok(authService.refresh(request));
    }

    @PostMapping("/password-setup/request-otp")
    public ApiResponse<Void> requestPasswordSetupOtp(
            @Valid @RequestBody RequestPasswordSetupOtpRequest request) {
        passwordSetupService.requestCode(request.email());
        return ApiResponse.ok(null,
                "If this email is eligible, a password setup code will be sent.");
    }

    @PostMapping("/password-setup/verify")
    public ApiResponse<Void> completePasswordSetup(
            @Valid @RequestBody CompletePasswordSetupRequest request) {
        boolean completed = passwordSetupService.completeSetup(
                request.email(), request.otp(), request.newPassword());
        if (!completed) {
            throw AppException.unauthorized("INVALID_SETUP_CODE",
                    "The setup code is invalid, expired, or no longer usable");
        }
        return ApiResponse.ok(null, "Password set successfully. You can now log in.");
    }

    @GetMapping("/me")
    public ApiResponse<UserResponse> me(@AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(authService.me(auth.id()));
    }
}