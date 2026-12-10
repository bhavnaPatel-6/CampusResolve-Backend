package com.campusResolve.dto;

import java.util.List;

public record AdminDepartmentAssignmentRequest(List<Long> departmentIds, Boolean allDepartments) {
}
