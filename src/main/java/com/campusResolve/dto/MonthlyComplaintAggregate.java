package com.campusResolve.dto;

public record MonthlyComplaintAggregate(Object year, Object month, Long complaintCount,
                                        Long responseBreaches, Long resolutionBreaches) {
}
