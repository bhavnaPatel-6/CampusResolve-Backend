package com.campusResolve.dto;

import com.campusResolve.entity.Complaint;
import com.campusResolve.enums.ComplaintStatus;
import com.campusResolve.enums.Priority;

import java.time.Instant;

public record SharedComplaintResponse(
        Long id,
        String trackingId,
        String title,
        String categoryName,
        Priority priority,
        ComplaintStatus status,
        String locationName,
        Instant createdAt) {

    public static SharedComplaintResponse from(Complaint complaint) {
        return new SharedComplaintResponse(
                complaint.getId(),
                complaint.getTrackingId(),
                complaint.getTitle(),
                complaint.getCategory().getName(),
                complaint.getPriority(),
                complaint.getStatus(),
                complaint.getLocation() == null ? null : complaint.getLocation().getName(),
                complaint.getCreatedAt());
    }
}
