package com.campusResolve.dto;

import java.time.LocalDate;
import java.util.List;

public record SuperAdminAnalyticsResponse(
        LocalDate startDate,
        LocalDate endDate,
        long totalComplaints,
        List<ComplaintStatusCountResponse> statusCounts,
        List<ComplaintPriorityCountResponse> priorityCounts,
        List<AnalyticsCountResponse> categoryCounts,
        long responseBreachedComplaints,
        long resolutionBreachedComplaints,
        List<DepartmentBreachAnalyticsResponse> departmentBreaches,
        List<MonthlyComplaintTrendResponse> monthlyTrend,
        ReviewAnalyticsResponse reviewMetrics) {
}
