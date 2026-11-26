package com.campusResolve.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ForwardComplaintRequest(
        @NotNull Long assigneeId,
        @Size(max = 500) String note) {
}
