package com.campusResolve.dto;

import com.campusResolve.enums.ComplaintStatus;

public record ComplaintStatusCountResponse(ComplaintStatus status, Long count) {
}
