package com.campusResolve.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DepartmentRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Size(max = 10) String code,
        boolean restricted) {
}
