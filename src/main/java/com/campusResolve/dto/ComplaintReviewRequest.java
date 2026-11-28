package com.campusResolve.dto;

import com.campusResolve.enums.ComplaintReviewDecision;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ComplaintReviewRequest(
        @NotNull ComplaintReviewDecision decision,
        @NotBlank @Size(max = 400) String reason) {
}
