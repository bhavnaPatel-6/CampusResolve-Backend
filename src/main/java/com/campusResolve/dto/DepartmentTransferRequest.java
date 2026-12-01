package com.campusResolve.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DepartmentTransferRequest(@NotNull Long departmentId,
                                        @NotBlank @Size(max = 400) String reason) {
}
