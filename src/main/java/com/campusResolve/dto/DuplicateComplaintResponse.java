package com.campusResolve.dto;

import com.campusResolve.entity.Complaint;
import com.campusResolve.enums.ComplaintStatus;
import com.campusResolve.enums.Priority;

import java.time.Instant;

public record DuplicateComplaintResponse(
        String trackingId,
        String title,
        ComplaintStatus status,
        Priority priority,
        String categoryName,
        String locationName,
        Instant createdAt,
        long upvoteCount,
        boolean upvotedByMe) {

    public static DuplicateComplaintResponse from(Complaint complaint, long upvoteCount, boolean upvotedByMe) {
        return new DuplicateComplaintResponse(
                complaint.getTrackingId(),
                complaint.getTitle(),
                complaint.getStatus(),
                complaint.getPriority(),
                complaint.getCategory().getName(),
                complaint.getLocation() == null ? null : complaint.getLocation().getName(),
                complaint.getCreatedAt(),
                upvoteCount,
                upvotedByMe);
    }
}
