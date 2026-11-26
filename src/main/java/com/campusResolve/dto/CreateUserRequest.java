package com.campusResolve.dto;

import com.campusResolve.enums.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateUserRequest(
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Email @Size(max = 150) String email,
        @NotBlank @Size(min = 12, max = 100) String password,
        @NotNull Role role,
        Long campusId,
        Long departmentId) {
}
