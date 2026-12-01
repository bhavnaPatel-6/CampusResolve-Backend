package com.campusResolve.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record StudentProfileUpdateRequest(
        @NotBlank @Size(max = 100) String branch,
        @NotBlank @Size(max = 30) String yearOfStudy) {
}
