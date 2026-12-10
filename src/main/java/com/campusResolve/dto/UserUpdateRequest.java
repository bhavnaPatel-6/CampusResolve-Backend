package com.campusResolve.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import java.util.List;

public record UserUpdateRequest(
        @Size(max = 120) String name,
        @Email @Size(max = 150) String email,
        Long campusId,
        Long departmentId,
        List<Long> departmentIds,
        Boolean allDepartments) {
}
