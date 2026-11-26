package com.campusResolve.dto;

public record AuthResponse(String accessToken, String tokenType, long expiresInSeconds,
                           String refreshToken, long refreshExpiresInSeconds, UserResponse user) {
}