package com.campusResolve.dto;

public record ReviewAnalyticsResponse(long rejectionEvents, long appealEvents,
                                      long confirmedMisuseComplaints) {
}
