package com.campusResolve.dto;

import com.campusResolve.entity.ComplaintStatusHistory;
import com.campusResolve.enums.ComplaintStatus;

import java.time.Instant;

public record TimelineEntryResponse(String trackingId, ComplaintStatus fromStatus, ComplaintStatus toStatus,
                                    String changedBy, String note, Instant createdAt) {

    // Transaction ke andar call karna (changedBy lazy hai)
    public static TimelineEntryResponse from(ComplaintStatusHistory h) {
        String who = (h.getChangedBy() == null) ? "System" : h.getChangedBy().getName();
        return new TimelineEntryResponse(h.getComplaint().getTrackingId(), h.getFromStatus(),
                h.getToStatus(), who, h.getNote(), h.getCreatedAt());
    }
}