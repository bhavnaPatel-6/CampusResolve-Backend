package com.campusResolve.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DeadlineExtensionCreateRequest(@Min(1) @Max(168) int hours,
                                             @NotBlank @Size(max = 400) String reason) {
}
