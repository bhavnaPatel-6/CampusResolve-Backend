package com.campusResolve.dto;

import com.campusResolve.entity.ComplaintDeadlineExtensionRequest;
import com.campusResolve.enums.WorkflowRequestStatus;
import java.time.Instant;

public record DeadlineExtensionResponse(Long id, String trackingId, String requestedBy,
                                        int requestedHours, String reason,
                                        WorkflowRequestStatus status, Instant createdAt,
                                        Instant decidedAt) {
    public static DeadlineExtensionResponse from(ComplaintDeadlineExtensionRequest request) {
        return new DeadlineExtensionResponse(request.getId(), request.getComplaint().getTrackingId(),
                request.getRequestedBy().getName(), request.getRequestedHours(), request.getReason(),
                request.getStatus(), request.getCreatedAt(), request.getDecidedAt());
    }
}
