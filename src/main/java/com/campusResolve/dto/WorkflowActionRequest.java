package com.campusResolve.dto;

import jakarta.validation.constraints.Size;

public record WorkflowActionRequest(@Size(max = 500) String note) {
}
