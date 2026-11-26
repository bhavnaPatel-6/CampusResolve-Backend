package com.campusResolve.dto;

import com.campusResolve.entity.InAppNotification;

import java.time.Instant;

public record NotificationResponse(
        Long id,
        String eventKey,
        String title,
        String message,
        String trackingId,
        Instant createdAt,
        Instant readAt) {

    public static NotificationResponse from(InAppNotification notification) {
        return new NotificationResponse(
                notification.getId(),
                notification.getEventKey(),
                notification.getTitle(),
                notification.getMessage(),
                notification.getComplaint().getTrackingId(),
                notification.getCreatedAt(),
                notification.getReadAt());
    }
}
