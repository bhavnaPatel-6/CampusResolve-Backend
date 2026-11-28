package com.campusResolve.dto;

public record DepartmentBreachAggregate(Long departmentId, String departmentName, Long complaintCount,
                                        Long responseBreaches, Long resolutionBreaches, Long totalBreached) {
}
