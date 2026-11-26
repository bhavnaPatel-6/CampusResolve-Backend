package com.campusResolve.dto;

import com.campusResolve.entity.User;
import com.campusResolve.enums.AccountStatus;
import com.campusResolve.enums.Role;

public record UserResponse(Long id, String name, String email, Role role,
                           AccountStatus accountStatus, boolean emailVerified) {

    public static UserResponse from(User u) {
        return new UserResponse(u.getId(), u.getName(), u.getEmail(), u.getRole(),
                u.getAccountStatus(), u.isEmailVerified());
    }
}