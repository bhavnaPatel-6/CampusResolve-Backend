package com.campusResolve.controller;

import com.campusResolve.common.ApiResponse;
import com.campusResolve.dto.AuthResponse;
import com.campusResolve.dto.ChangePasswordRequest;
import com.campusResolve.dto.LoginRequest;
import com.campusResolve.dto.RefreshRequest;
import com.campusResolve.dto.StudentProfileUpdateRequest;
import com.campusResolve.dto.UserResponse;
import com.campusResolve.security.AuthUser;
import com.campusResolve.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ApiResponse<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok(authService.login(request));
    }

    @PostMapping("/refresh")
    public ApiResponse<AuthResponse> refresh(@Valid @RequestBody RefreshRequest request) {
        return ApiResponse.ok(authService.refresh(request));
    }

    @PostMapping("/change-password")
    public ApiResponse<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request,
                                            @AuthenticationPrincipal AuthUser auth) {
        authService.changePassword(auth.id(), request);
        return ApiResponse.ok(null, "Password changed successfully");
    }

    @GetMapping("/me")
    public ApiResponse<UserResponse> me(@AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(authService.me(auth.id()));
    }

    @PutMapping("/profile")
    @PreAuthorize("hasRole('USER')")
    public ApiResponse<UserResponse> updateProfile(
            @Valid @RequestBody StudentProfileUpdateRequest request,
            @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(authService.updateStudentProfile(auth, request));
    }
}