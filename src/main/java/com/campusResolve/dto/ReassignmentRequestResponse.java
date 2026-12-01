package com.campusResolve.dto;

import com.campusResolve.entity.ComplaintReassignmentRequest;
import com.campusResolve.enums.WorkflowRequestStatus;
import java.time.Instant;

public record ReassignmentRequestResponse(Long id, String trackingId, String requestedBy,
                                          Long requestedAssigneeId, String reason,
                                          WorkflowRequestStatus status, String decisionReason,
                                          Instant createdAt, Instant decidedAt) {
    public static ReassignmentRequestResponse from(ComplaintReassignmentRequest request) {
        return new ReassignmentRequestResponse(request.getId(), request.getComplaint().getTrackingId(),
                request.getRequestedBy().getName(),
                request.getRequestedAssignee() == null ? null : request.getRequestedAssignee().getId(),
                request.getReason(), request.getStatus(),
                request.getDecisionReason(), request.getCreatedAt(), request.getDecidedAt());
    }
}
