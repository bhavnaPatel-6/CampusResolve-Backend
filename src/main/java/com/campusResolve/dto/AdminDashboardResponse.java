package com.campusResolve.dto;

import java.util.List;

public record AdminDashboardResponse(
        long unassignedComplaints,
        long responseBreaches,
        long resolutionBreaches,
        List<WorkloadResponse> supervisorWorkload) {
}
