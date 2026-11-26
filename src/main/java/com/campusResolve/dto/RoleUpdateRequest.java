package com.campusResolve.dto;

import com.campusResolve.enums.Role;
import jakarta.validation.constraints.NotNull;

public record RoleUpdateRequest(@NotNull Role role, Long departmentId) {
}
