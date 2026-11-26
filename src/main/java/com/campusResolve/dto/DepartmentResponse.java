package com.campusResolve.dto;

import com.campusResolve.entity.Department;

public record DepartmentResponse(Long id, String name, String code, boolean restricted) {

    public static DepartmentResponse from(Department d) {
        return new DepartmentResponse(d.getId(), d.getName(), d.getCode(), d.isRestricted());
    }
}