package com.campusResolve.dto;

import com.campusResolve.enums.StudentCategory;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record StudentCreateRequest(
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Size(max = 50) String rollNumber,
        @NotBlank @Email @Size(max = 150) String email,
        @Size(max = 20) String mobileNumber,
        @Size(max = 100) String branch,
        @Size(max = 30) String yearOfStudy,
        Long campusId,
        Long departmentId,
        @NotNull StudentCategory studentCategory) {
}
