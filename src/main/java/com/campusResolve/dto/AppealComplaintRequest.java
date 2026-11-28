package com.campusResolve.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AppealComplaintRequest(
        @NotBlank @Size(max = 400) String reason) {
}
