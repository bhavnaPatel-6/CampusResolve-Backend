package com.campusResolve.dto;

import java.time.Instant;
import java.util.List;

public record PublicStatusResponse(Instant generatedAt, long openComplaints,
                                  long resolvedComplaints, Double averageResolutionHours,
                                  List<PublicCampusMetricResponse> campuses) {
}
