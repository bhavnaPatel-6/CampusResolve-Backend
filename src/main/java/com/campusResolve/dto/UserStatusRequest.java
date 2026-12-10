package com.campusResolve.dto;

import com.campusResolve.enums.AccountStatus;
import jakarta.validation.constraints.NotNull;

public record UserStatusRequest(@NotNull AccountStatus accountStatus) {
}
