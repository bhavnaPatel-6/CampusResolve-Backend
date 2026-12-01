package com.campusResolve.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "complaint_checklist_steps",
        indexes = @Index(name = "idx_complaint_checklist", columnList = "complaint_id"))
public class ComplaintChecklistStep {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "complaint_id", nullable = false)
    private Complaint complaint;

    @Column(nullable = false, length = 200)
    private String label;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    private Instant completedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "completed_by_id")
    private User completedBy;

    protected ComplaintChecklistStep() {
    }

    public ComplaintChecklistStep(Complaint complaint, String label, int displayOrder) {
        this.complaint = complaint;
        this.label = label;
        this.displayOrder = displayOrder;
    }

    public Long getId() { return id; }
    public Complaint getComplaint() { return complaint; }
    public String getLabel() { return label; }
    public int getDisplayOrder() { return displayOrder; }
    public Instant getCompletedAt() { return completedAt; }
    public User getCompletedBy() { return completedBy; }
    public boolean isCompleted() { return completedAt != null; }
    public void complete(User user) {
        this.completedAt = Instant.now();
        this.completedBy = user;
    }
    public void reopen() {
        this.completedAt = null;
        this.completedBy = null;
    }
}
