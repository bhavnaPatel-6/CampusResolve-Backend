package com.campusResolve.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "user_audit_logs", indexes = @Index(name = "idx_user_audit_subject", columnList = "subject_user_id"))
public class UserAuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "actor_user_id", nullable = false)
    private User actor;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subject_user_id", nullable = false)
    private User subject;

    @Column(nullable = false, length = 40)
    private String action;

    @Column(length = 500)
    private String details;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected UserAuditLog() {}

    public UserAuditLog(User actor, User subject, String action, String details) {
        this.actor = actor;
        this.subject = subject;
        this.action = action;
        this.details = details;
    }

    public Long getId() { return id; }
    public User getActor() { return actor; }
    public User getSubject() { return subject; }
    public String getAction() { return action; }
    public String getDetails() { return details; }
    public Instant getCreatedAt() { return createdAt; }
}
