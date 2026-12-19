package com.campusResolve.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.campusResolve.enums.StudentCategory;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record StudentCreateRequest(
        @NotBlank @Size(max = 120) String name,
        @JsonAlias({"enrollmentNumber", "collegeId"})
        @NotBlank @Size(max = 50) String rollNumber,
        @NotBlank @Email @Size(max = 150) String email,
        @JsonAlias("phoneNumber")
        @Size(max = 20) String mobileNumber,
        @JsonAlias("degreeAndBranch")
        @NotBlank @Size(max = 100) String branch,
        @JsonAlias("academicYear")
        @NotBlank @Size(max = 30) String yearOfStudy,
        @NotNull Long campusId,
        Long departmentId,
        @NotNull StudentCategory studentCategory) {
}
