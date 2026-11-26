package com.campusResolve.dto;

import com.campusResolve.enums.Priority;
import jakarta.validation.constraints.NotNull;

public record PriorityChangeRequest(@NotNull Priority priority) {
}
