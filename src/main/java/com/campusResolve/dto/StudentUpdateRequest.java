package com.campusResolve.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

public record StudentUpdateRequest(
        @Size(max = 120) String name,
        @JsonAlias({"enrollmentNumber", "collegeId"})
        @Size(max = 50) String rollNumber,
        @Email @Size(max = 150) String email,
        @JsonAlias("phoneNumber")
        @Size(max = 20) String mobileNumber,
        @JsonAlias("degreeAndBranch")
        @Size(max = 100) String branch,
        @JsonAlias("academicYear")
        @Size(max = 30) String yearOfStudy,
        Long campusId,
        Long departmentId) {
}
