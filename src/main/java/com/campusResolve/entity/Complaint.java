package com.campusResolve.entity;

import com.campusResolve.enums.ComplaintStatus;
import com.campusResolve.enums.ComplaintRoutingType;
import com.campusResolve.enums.Priority;
import jakarta.persistence.*;

import java.time.Duration;
import java.time.Instant;

@Entity
@Table(name = "complaints", indexes = {
        @Index(name = "idx_complaint_status", columnList = "status"),
        @Index(name = "idx_complaint_submitted_by", columnList = "submitted_by_id"),
        @Index(name = "idx_complaint_misuse_by_date",
                columnList = "submitted_by_id,intentional_misuse_confirmed_at"),
        @Index(name = "idx_complaint_department", columnList = "department_id"),
        @Index(name = "idx_complaint_resolution_due", columnList = "resolution_due_at")
})
public class Complaint {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // CMP-2026-000123
    @Column(unique = true, length = 30)
    private String trackingId;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id")
    private Category category;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "department_id")
    private Department department;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "location_id")
    private Location location;

    // Transport ke liye: bus number / route / stop
    @Column(length = 30)
    private String busNumber;
    @Column(length = 100)
    private String route;
    @Column(length = 100)
    private String stop;

    @Column(name = "is_shared", nullable = false, columnDefinition = "boolean default false")
    private boolean shared;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Priority priority;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ComplaintStatus status = ComplaintStatus.SUBMITTED;

    @Enumerated(EnumType.STRING)
    @Column(name = "routing_type", length = 20)
    private ComplaintRoutingType routingType = ComplaintRoutingType.SUPERVISOR;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "submitted_by_id")
    private User submittedBy;

    // Step 11 mein auto-assignment yahan supervisor bharegi
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_supervisor_id")
    private User assignedSupervisor;

    // SLA: breach sirf flag hai, status nahi
    @Column(name = "response_due_at", nullable = false)
    private Instant responseDueAt;

    @Column(name = "resolution_due_at", nullable = false)
    private Instant resolutionDueAt;

    private Instant firstResponseAt;
    private Instant resolvedAt;
    private Instant closedAt;
    private Long resolutionMinutes;

    private boolean responseBreached;
    private boolean resolutionBreached;
    private boolean responseWarned75;
    private boolean responseWarned90;
    private boolean resolutionWarned75;
    private boolean resolutionWarned90;
    private boolean priorityEscalated;
    private boolean secondLevelEscalated;
    private int reopenCount;
    @Column(name = "rejection_appeal_used", nullable = false, columnDefinition = "boolean default false")
    private boolean rejectionAppealUsed;
    @Column(name = "intentional_misuse_confirmed_at")
    private Instant intentionalMisuseConfirmedAt;

    @Version
    private Long version;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    private Instant updatedAt;

    protected Complaint() {
    }

    public Complaint(String title, String description, Category category, Department department,
                     Location location, Priority priority, User submittedBy,
                     Instant responseDueAt, Instant resolutionDueAt) {
        this.title = title;
        this.description = description;
        this.category = category;
        this.department = department;
        this.location = location;
        this.priority = priority;
        this.submittedBy = submittedBy;
        this.responseDueAt = responseDueAt;
        this.resolutionDueAt = resolutionDueAt;
    }
    public void setFirstResponseAt(Instant firstResponseAt) { this.firstResponseAt = firstResponseAt; }
    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getTrackingId() { return trackingId; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public Category getCategory() { return category; }
    public Department getDepartment() { return department; }
    public Location getLocation() { return location; }
    public String getBusNumber() { return busNumber; }
    public String getRoute() { return route; }
    public String getStop() { return stop; }
    public boolean isShared() { return shared; }
    public Priority getPriority() { return priority; }
    public ComplaintStatus getStatus() { return status; }
    public ComplaintRoutingType getRoutingType() {
        return routingType == null ? ComplaintRoutingType.SUPERVISOR : routingType;
    }
    public User getSubmittedBy() { return submittedBy; }
    public User getAssignedSupervisor() { return assignedSupervisor; }
    public Instant getResponseDueAt() { return responseDueAt; }
    public Instant getResolutionDueAt() { return resolutionDueAt; }
    public Instant getFirstResponseAt() { return firstResponseAt; }
    public Instant getResolvedAt() { return resolvedAt; }
    public Instant getClosedAt() { return closedAt; }
    public Long getResolutionMinutes() { return resolutionMinutes; }
    public boolean isResponseBreached() { return responseBreached; }
    public boolean isResolutionBreached() { return resolutionBreached; }
    public boolean isResponseWarned75() { return responseWarned75; }
    public boolean isResponseWarned90() { return responseWarned90; }
    public boolean isResolutionWarned75() { return resolutionWarned75; }
    public boolean isResolutionWarned90() { return resolutionWarned90; }
    public boolean isPriorityEscalated() { return priorityEscalated; }
    public boolean isSecondLevelEscalated() { return secondLevelEscalated; }
    public int getReopenCount() { return reopenCount; }
    public boolean isRejectionAppealUsed() { return rejectionAppealUsed; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Instant getIntentionalMisuseConfirmedAt() { return intentionalMisuseConfirmedAt; }

    public void setTrackingId(String trackingId) { this.trackingId = trackingId; }
    public void setBusNumber(String busNumber) { this.busNumber = busNumber; }
    public void setRoute(String route) { this.route = route; }
    public void setStop(String stop) { this.stop = stop; }
    public void setShared(boolean shared) { this.shared = shared; }
    public void setStatus(ComplaintStatus status) { this.status = status; }
    public void setRoutingType(ComplaintRoutingType routingType) { this.routingType = routingType; }
    public void setDepartment(Department department) { this.department = department; }
    public void setAssignedSupervisor(User assignedSupervisor) { this.assignedSupervisor = assignedSupervisor; }
    public void setResolvedAt(Instant resolvedAt) {
        this.resolvedAt = resolvedAt;
        this.resolutionMinutes = resolvedAt == null ? null
                : Math.max(0, Duration.between(createdAt, resolvedAt).toMinutes());
    }
    public void setClosedAt(Instant closedAt) { this.closedAt = closedAt; }
    public void incrementReopenCount() { this.reopenCount++; }
    public void markRejectionAppealUsed() { this.rejectionAppealUsed = true; }
    public void resetRejectionAppealUsed() { this.rejectionAppealUsed = false; }
    public void confirmIntentionalMisuse(Instant confirmedAt) {
        this.intentionalMisuseConfirmedAt = confirmedAt;
    }
    public void clearIntentionalMisuseConfirmation() {
        this.intentionalMisuseConfirmedAt = null;
    }
    public void setPriority(Priority priority) { this.priority = priority; }
    public void setResponseDueAt(Instant responseDueAt) { this.responseDueAt = responseDueAt; }
    public void setResolutionDueAt(Instant resolutionDueAt) { this.resolutionDueAt = resolutionDueAt; }
    public void markResponseBreached() { this.responseBreached = true; }
    public void markResolutionBreached() { this.resolutionBreached = true; }
    public void markResponseWarned75() { this.responseWarned75 = true; }
    public void markResponseWarned90() { this.responseWarned90 = true; }
    public void markResolutionWarned75() { this.resolutionWarned75 = true; }
    public void markResolutionWarned90() { this.resolutionWarned90 = true; }
    public void markPriorityEscalated() { this.priorityEscalated = true; }
    public void markSecondLevelEscalated() { this.secondLevelEscalated = true; }
}