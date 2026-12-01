package com.campusResolve.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "complaint_pins",
        uniqueConstraints = @UniqueConstraint(name = "uk_complaint_pin_user", columnNames = {"complaint_id", "user_id"}))
public class ComplaintPin {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "complaint_id", nullable = false)
    private Complaint complaint;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected ComplaintPin() {
    }

    public ComplaintPin(Complaint complaint, User user) {
        this.complaint = complaint;
        this.user = user;
    }

    public Long getId() { return id; }
    public Complaint getComplaint() { return complaint; }
    public User getUser() { return user; }
    public Instant getCreatedAt() { return createdAt; }
}
