package com.campusResolve.dto;

import java.util.List;

public record AdminDepartmentAssignmentResponse(Long adminId, boolean allDepartments,
                                                List<Long> departmentIds) {
}
