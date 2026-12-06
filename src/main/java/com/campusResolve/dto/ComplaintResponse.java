package com.campusResolve.dto;

import com.campusResolve.entity.Complaint;
import com.campusResolve.enums.ComplaintStatus;
import com.campusResolve.enums.ComplaintRoutingType;
import com.campusResolve.enums.Priority;
import com.campusResolve.enums.Role;

import java.time.Instant;

public record ComplaintResponse(
        Long id,
        String trackingId,
        String title,
        String description,
        ComplaintStatus status,
        Priority priority,
        Long categoryId,
        String categoryName,
        Long departmentId,
        String departmentName,
        ComplaintRoutingType routingType,
        Long locationId,
        String busNumber,
        String route,
        String stop,
        Long assigneeId,
        String assigneeName,
        Role assigneeRole,
        Instant responseDueAt,
        Instant resolutionDueAt,
        Instant createdAt,
        boolean shared) {

    // Transaction ke andar (service se) hi call karna, kyunki category/department lazy hain
    public static ComplaintResponse from(Complaint c) {
        return new ComplaintResponse(
                c.getId(),
                c.getTrackingId(),
                c.getTitle(),
                c.getDescription(),
                c.getStatus(),
                c.getPriority(),
                c.getCategory().getId(),
                c.getCategory().getName(),
                c.getDepartment().getId(),
                c.getDepartment().getName(),
                c.getRoutingType(),
                c.getLocation() == null ? null : c.getLocation().getId(),
                c.getBusNumber(),
                c.getRoute(),
                c.getStop(),
                c.getAssignedSupervisor() == null ? null : c.getAssignedSupervisor().getId(),
                c.getAssignedSupervisor() == null ? null : c.getAssignedSupervisor().getName(),
                c.getAssignedSupervisor() == null ? null : c.getAssignedSupervisor().getRole(),
                c.getResponseDueAt(),
                c.getResolutionDueAt(),
                c.getCreatedAt(),
                c.isShared());
    }
}