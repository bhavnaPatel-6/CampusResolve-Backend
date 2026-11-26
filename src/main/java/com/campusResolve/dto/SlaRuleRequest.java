package com.campusResolve.dto;

import jakarta.validation.constraints.Positive;

public record SlaRuleRequest(
        @Positive int responseMinutes,
        @Positive int resolutionMinutes) {
}
