package com.campusResolve.dto;

import java.time.Instant;
import java.util.List;

public record CampusPulseResponse(Long campusId, String campusName, Instant from, Instant to,
                                  long visibleReportCount,
                                  List<CampusPulseLocationResponse> hotspots,
                                  List<CampusPulseTrendResponse> monthlyTrend) {
}
