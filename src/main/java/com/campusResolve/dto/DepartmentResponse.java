package com.campusResolve.dto;

import com.campusResolve.entity.Department;
import com.campusResolve.entity.User;

public record DepartmentResponse(Long id, String name, String code, boolean restricted,
                                 Long defaultResponsibleAdminId, String defaultResponsibleAdminName) {

    public static DepartmentResponse from(Department d) {
        User admin = d.getDefaultResponsibleAdmin();
        return new DepartmentResponse(d.getId(), d.getName(), d.getCode(), d.isRestricted(),
                admin == null ? null : admin.getId(), admin == null ? null : admin.getName());
    }
}