package com.campusResolve.dto;

import jakarta.validation.constraints.NotNull;

public record DefaultResponsibleAdminRequest(@NotNull Long adminId) {
}
