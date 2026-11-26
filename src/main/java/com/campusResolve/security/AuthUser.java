package com.campusResolve.security;

import com.campusResolve.enums.Role;

public record AuthUser(Long id, String email, Role role) {
}