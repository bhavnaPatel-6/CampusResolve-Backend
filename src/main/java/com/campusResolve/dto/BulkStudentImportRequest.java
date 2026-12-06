package com.campusResolve.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record BulkStudentImportRequest(
        @NotEmpty @Size(max = 500) List<@NotBlank @Email @Size(max = 150) String> emails,
        Long campusId,
        Long departmentId) {
}
