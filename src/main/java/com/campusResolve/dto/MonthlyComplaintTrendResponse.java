package com.campusResolve.dto;

public record MonthlyComplaintTrendResponse(int year, int month, long complaintCount,
                                            long responseBreaches, long resolutionBreaches) {
}
