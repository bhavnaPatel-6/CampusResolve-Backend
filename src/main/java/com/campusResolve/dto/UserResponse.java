package com.campusResolve.dto;

import com.campusResolve.entity.User;
import com.campusResolve.enums.AccountStatus;
import com.campusResolve.enums.Role;

public record UserResponse(Long id, String name, String email, String collegeId,
                           String branch, String yearOfStudy, Role role,
                           Long campusId, String campusName, Long departmentId, String departmentName,
                           Boolean availableForAssignment, AccountStatus accountStatus,
                           boolean emailVerified) {

    public static UserResponse from(User u) {
        Long campusId = u.getCampus() == null ? null : u.getCampus().getId();
        String campusName = u.getCampus() == null ? null : u.getCampus().getName();
        Long departmentId = u.getDepartment() == null ? null : u.getDepartment().getId();
        String departmentName = u.getDepartment() == null ? null : u.getDepartment().getName();
        Boolean availableForAssignment = u.getRole() == Role.SUPERVISOR
                ? u.isAvailableForAssignment() : null;
        return new UserResponse(u.getId(), u.getName(), u.getEmail(), u.getCollegeId(),
                u.getBranch(), u.getYearOfStudy(), u.getRole(),
                campusId, campusName, departmentId, departmentName, availableForAssignment,
                u.getAccountStatus(), u.isEmailVerified());
    }
}