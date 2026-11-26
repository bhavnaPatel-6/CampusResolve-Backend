package com.campusResolve.dto;

import com.campusResolve.enums.Priority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CategoryRequest(
        @NotBlank @Size(max = 150) String name,
        @NotNull Long departmentId,
        @NotNull Priority defaultPriority,
        boolean forceCritical,
        boolean restricted) {
}
