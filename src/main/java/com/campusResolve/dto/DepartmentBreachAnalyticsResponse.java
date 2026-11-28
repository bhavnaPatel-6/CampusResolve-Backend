package com.campusResolve.dto;

public record DepartmentBreachAnalyticsResponse(
        Long departmentId,
        String departmentName,
        long complaintCount,
        long responseBreaches,
        double responseBreachRatePercent,
        long resolutionBreaches,
        double resolutionBreachRatePercent,
        long totalBreachedComplaints) {
}
