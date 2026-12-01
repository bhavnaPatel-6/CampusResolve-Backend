package com.campusResolve.dto;

public record PublicCampusMetricResponse(Long campusId, String campusName,
                                         long openComplaints, long resolvedComplaints,
                                         Double averageResolutionHours) {
}
