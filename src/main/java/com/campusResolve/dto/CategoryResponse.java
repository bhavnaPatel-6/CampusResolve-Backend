package com.campusResolve.dto;

import com.campusResolve.entity.Category;
import com.campusResolve.enums.Priority;

public record CategoryResponse(Long id, String name, Long departmentId,
                               Priority defaultPriority, boolean forceCritical, boolean restricted) {

    public static CategoryResponse from(Category c) {
        return new CategoryResponse(c.getId(), c.getName(), c.getDepartment().getId(),
                c.getDefaultPriority(), c.isForceCritical(), c.isRestricted());
    }
}