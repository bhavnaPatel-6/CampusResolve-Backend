package com.campusResolve.dto;

import com.campusResolve.enums.Role;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record RoleUpdateRequest(@NotNull Role role, Long departmentId, List<Long> departmentIds,
                                Boolean allDepartments) {
    public RoleUpdateRequest(Role role, Long departmentId) {
        this(role, departmentId, null, false);
    }
}
