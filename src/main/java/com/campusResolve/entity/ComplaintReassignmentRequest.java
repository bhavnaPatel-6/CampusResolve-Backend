package com.campusResolve.entity;

import com.campusResolve.enums.WorkflowRequestStatus;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "complaint_reassignment_requests",
        indexes = @Index(name = "idx_reassignment_status", columnList = "status,created_at"))
public class ComplaintReassignmentRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "complaint_id", nullable = false)
    private Complaint complaint;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requested_by_id", nullable = false)
    private User requestedBy;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "requested_assignee_id")
    private User requestedAssignee;
    @Column(nullable = false, length = 400)
    private String reason;
    @Column(length = 400)
    private String decisionReason;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private WorkflowRequestStatus status = WorkflowRequestStatus.PENDING;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "decided_by_id")
    private User decidedBy;
    private Instant decidedAt;
    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected ComplaintReassignmentRequest() {
    }

    public ComplaintReassignmentRequest(Complaint complaint, User requestedBy, User requestedAssignee,
                                        String reason) {
        this.complaint = complaint;
        this.requestedBy = requestedBy;
        this.requestedAssignee = requestedAssignee;
        this.reason = reason;
    }
    public Long getId() { return id; }
    public Complaint getComplaint() { return complaint; }
    public User getRequestedBy() { return requestedBy; }
    public User getRequestedAssignee() { return requestedAssignee; }
    public String getReason() { return reason; }
    public String getDecisionReason() { return decisionReason; }
    public WorkflowRequestStatus getStatus() { return status; }
    public User getDecidedBy() { return decidedBy; }
    public Instant getDecidedAt() { return decidedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void decide(WorkflowRequestStatus status, User actor, String reason) {
        this.status = status;
        this.decidedBy = actor;
        this.decidedAt = Instant.now();
        this.decisionReason = reason;
    }
}
