package com.campusResolve.dto;

import com.campusResolve.entity.User;
import com.campusResolve.enums.AccountStatus;
import com.campusResolve.enums.Role;
import com.campusResolve.enums.StudentCategory;
import java.util.List;

public record UserResponse(Long id, String name, String email, String collegeId,
                           String enrollmentNumber, String branch, String degreeAndBranch,
                           String yearOfStudy, String academicYear, Role role,
                           Long campusId, String campusName, Long departmentId, String departmentName,
                           Boolean availableForAssignment, AccountStatus accountStatus,
                           boolean emailVerified, String mobileNumber, StudentCategory studentCategory,
                           List<DepartmentResponse> assignedDepartments, boolean allDepartments) {

    public static UserResponse from(User u) {
        Long campusId = u.getCampus() == null ? null : u.getCampus().getId();
        String campusName = u.getCampus() == null ? null : u.getCampus().getName();
        Long departmentId = u.getDepartment() == null ? null : u.getDepartment().getId();
        String departmentName = u.getDepartment() == null ? null : u.getDepartment().getName();
        Boolean availableForAssignment = u.getRole() == Role.SUPERVISOR
                ? u.isAvailableForAssignment() : null;
        return new UserResponse(u.getId(), u.getName(), u.getEmail(), u.getCollegeId(),
                u.getCollegeId(), u.getBranch(), u.getBranch(), u.getYearOfStudy(),
                u.getYearOfStudy(), u.getRole(),
                campusId, campusName, departmentId, departmentName, availableForAssignment,
                u.getAccountStatus(), u.isEmailVerified(), u.getMobileNumber(),
                u.getStudentCategory(),
                u.getAssignedDepartments().stream().map(DepartmentResponse::from).sorted(
                        (a, b) -> a.name().compareToIgnoreCase(b.name())).toList(),
                u.hasAllDepartments());
    }
}