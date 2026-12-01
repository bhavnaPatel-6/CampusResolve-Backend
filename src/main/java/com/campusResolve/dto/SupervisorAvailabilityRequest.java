package com.campusResolve.dto;

import jakarta.validation.constraints.NotNull;

public record SupervisorAvailabilityRequest(@NotNull Boolean available) {
}
