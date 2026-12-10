package com.campusResolve.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import com.campusResolve.enums.StudentCategory;

public record StudentProfileUpdateRequest(
        @NotBlank @Size(max = 100) String branch,
        @NotBlank @Size(max = 30) String yearOfStudy,
        @Size(max = 20) String mobileNumber,
        StudentCategory studentCategory) {

    public StudentProfileUpdateRequest(String branch, String yearOfStudy) {
        this(branch, yearOfStudy, null, null);
    }
}
