package com.campusResolve.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ReplaceCategoryChecklistRequest(
        @NotNull @Size(max = 30) @Valid List<ChecklistItemRequest> items) {
}
