package com.campusResolve.dto;

import jakarta.validation.constraints.NotNull;

public record ChecklistCompletionRequest(@NotNull Boolean completed) {
}
