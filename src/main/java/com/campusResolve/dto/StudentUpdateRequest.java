package com.campusResolve.dto;

import jakarta.validation.constraints.Size;

public record StudentUpdateRequest(
        @Size(max = 120) String name,
        @Size(max = 50) String rollNumber,
        @Size(max = 20) String mobileNumber,
        @Size(max = 100) String branch,
        @Size(max = 30) String yearOfStudy,
        Long campusId,
        Long departmentId) {
}
