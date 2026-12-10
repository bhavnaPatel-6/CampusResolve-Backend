package com.campusResolve.dto;

import com.campusResolve.enums.StudentCategory;
import jakarta.validation.constraints.NotNull;

public record StudentCategoryUpdateRequest(@NotNull StudentCategory studentCategory) {
}
