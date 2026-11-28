package com.campusResolve.dto;

import com.campusResolve.enums.Priority;

public record ComplaintPriorityCountResponse(Priority priority, Long count) {
}
